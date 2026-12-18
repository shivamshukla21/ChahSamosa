import { constantTimeEqual, getIstDateKey, getIstMonthKey, haversineMeters, hmacSha256Hex } from './crypto';
import { runVendorEodSettlement } from './eod';
import { createUnifiedRefund, type PaymentProviderName } from './paymentProvider';
import { createRazorpayRefund, ensureRazorpayPaymentCaptured } from './razorpay';
import { sendFcmPushToUser, sendFcmPushToZoneCustomers } from './push';
import { processServedOrderMilestonesAndReferrals } from './referrals';
import {
  AppHttpError,
  type AppRole,
  type Env,
  type PipelineContext,
  type PipelineStepRow,
  type StepTrace,
  type TriggerExecutionState,
  type TriggerSeverity,
} from './types';

interface ServiceHandler {
  execute(ctx: PipelineContext, config: Record<string, unknown>): Promise<void>;
  compensate?(ctx: PipelineContext): Promise<void>;
}

interface CommissionSlab {
  maxOrders: number;
  bps: number;
}

interface OrderCartItemInput {
  menuItemId: string;
  qty: number;
}

interface CachedPipelineDef {
  isActive: boolean;
  steps: PipelineStepRow[];
}

export async function loadDynamicRules(env: Env): Promise<Record<string, string>> {
  const cached = await env.CACHE_KV.get('rules:all', 'json');
  if (cached && typeof cached === 'object') {
    return cached as Record<string, string>;
  }
  const rows = await env.DB.prepare(`SELECT rule_key, rule_value_json FROM platform_rules`).all<{
    rule_key: string;
    rule_value_json: string;
  }>();
  const map: Record<string, string> = {};
  for (const r of rows.results ?? []) {
    map[r.rule_key] = r.rule_value_json;
  }
  await env.CACHE_KV.put('rules:all', JSON.stringify(map), { expirationTtl: 300 });
  return map;
}

export async function loadTriggerDefinition(env: Env, triggerCode: string): Promise<CachedPipelineDef | null> {
  const kvKey = `pipeline:${triggerCode}`;
  const cached = await env.CACHE_KV.get(kvKey, 'json');
  if (cached && typeof cached === 'object' && 'steps' in (cached as Record<string, unknown>)) {
    return cached as CachedPipelineDef;
  }
  const triggerRow = await env.DB.prepare(`SELECT is_active FROM triggers_master WHERE trigger_code = ? LIMIT 1`)
    .bind(triggerCode)
    .first<{ is_active: number }>();
  if (!triggerRow) return null;

  const rows = await env.DB.prepare(
    `SELECT p.id, p.trigger_code, p.service_code, s.handler_key, p.step_order, p.is_enabled,
            p.config_json, s.timeout_ms, s.max_retries, s.is_critical, s.supports_rollback
     FROM trigger_service_pipeline p
     JOIN services_registry s ON s.service_code = p.service_code
     WHERE p.trigger_code = ? AND p.is_enabled = 1
     ORDER BY p.step_order ASC`,
  )
    .bind(triggerCode)
    .all<PipelineStepRow>();

  const def: CachedPipelineDef = {
    isActive: Number(triggerRow.is_active) === 1,
    steps: rows.results ?? [],
  };
  await env.CACHE_KV.put(kvKey, JSON.stringify(def), { expirationTtl: 300 });
  return def;
}

export async function loadOrderedPipelineSteps(env: Env, triggerCode: string): Promise<PipelineStepRow[]> {
  const def = await loadTriggerDefinition(env, triggerCode);
  return def && def.isActive ? def.steps : [];
}

async function broadcastToVendorBoard(env: Env, vendorId: string, event: Record<string, unknown>): Promise<void> {
  const id = env.VENDOR_BOARD_DO.idFromName(vendorId);
  const stub = env.VENDOR_BOARD_DO.get(id);
  await stub.fetch('https://vendor-board.internal/broadcast', {
    method: 'POST',
    body: JSON.stringify(event),
  });
}

const SERVICE_HANDLERS: Record<string, ServiceHandler> = {
  // Step 1: GPS proximity check for walk-in QR discount eligibility
  GeoProximityCheck: {
    async execute(ctx, config) {
      const vendorId = String(ctx.payload.vendorId ?? '');
      const orderMode = String(ctx.payload.orderMode ?? 'PREORDER');
      const vendor = await ctx.env.DB.prepare(`SELECT * FROM vendors WHERE id = ? AND is_open = 1`)
        .bind(vendorId)
        .first<Record<string, unknown>>();
      if (!vendor) {
        throw new AppHttpError(404, 'VENDOR_UNAVAILABLE', 'Tapri Closed or Not Found', 'This tapri is currently closed.');
      }
      const acceptsPreorders = Number(vendor.accepts_preorders ?? 1) === 1;
      if (orderMode === 'PREORDER' && !acceptsPreorders) {
        throw new AppHttpError(
          409,
          'PREORDERS_DISABLED',
          'Walk-In Orders Only',
          'This counter is currently accepting walk-in orders only. Scan the counter QR at the tapri to order.',
        );
      }
      ctx.state.vendor = vendor;

      const maxRadius = Number(ctx.rules.walkin_geo_radius_meters ?? '150');
      const userLat = typeof ctx.payload.userLat === 'number' ? ctx.payload.userLat : null;
      const userLng = typeof ctx.payload.userLng === 'number' ? ctx.payload.userLng : null;
      let effectiveMode = orderMode;
      let distanceMeters = -1;

      if (userLat !== null && userLng !== null) {
        distanceMeters = haversineMeters(userLat, userLng, Number(vendor.lat), Number(vendor.lng));
      }

      if (orderMode === 'WALKIN_QR') {
        if (distanceMeters < 0 || distanceMeters > maxRadius) {
          if (config.fallbackToPreorderIfDenied && acceptsPreorders) {
            effectiveMode = 'PREORDER';
          } else if (!config.fallbackToPreorderIfDenied) {
            throw new AppHttpError(
              403,
              'OUTSIDE_TAPRI_RADIUS',
              'Move Closer to Counter',
              `Walk-in QR discount requires being within ${maxRadius}m of the tapri.`,
            );
          }
        }
      }
      const rawSlot = Math.floor(Number(ctx.payload.pickupSlotMinutes ?? 0));
      const pickupSlotMinutes = effectiveMode === 'PREORDER' ? Math.max(5, Math.min(60, rawSlot || 10)) : 0;
      ctx.state.effectiveOrderMode = effectiveMode;
      ctx.state.pickupSlotMinutes = pickupSlotMinutes;
      ctx.state.distanceMeters = distanceMeters;
    },
  },

  // Step 2: Atomic conditional stock lock (with Saga compensation!)
  AtomicStockLock: {
    async execute(ctx, config) {
      const vendorId = String(ctx.payload.vendorId ?? '');
      const items = (ctx.payload.items as OrderCartItemInput[] | undefined) ?? [];
      if (!Array.isArray(items) || items.length === 0) {
        throw new AppHttpError(400, 'EMPTY_CART', 'Empty Cart', 'Select at least one hot item before checkout.');
      }

      const lockTtlSec = Number(config.lockTtlSeconds ?? 300);
      const now = Date.now();
      const expiresAt = now + lockTtlSec * 1000;
      const lockedLines: Array<{
        lockId: string;
        menuItemId: string;
        name: string;
        qty: number;
        unitPricePaise: number;
        lineTotalPaise: number;
      }> = [];

      for (const item of items) {
        const qty = Math.floor(Number(item.qty));
        if (qty <= 0 || qty > 30) {
          throw new AppHttpError(400, 'INVALID_QTY', 'Invalid Quantity', 'Item quantity must be between 1 and 30.');
        }

        const menuRow = await ctx.env.DB.prepare(
          `SELECT id, name, price_paise, stock_qty, is_auto_stock FROM menu_items
           WHERE id = ? AND vendor_id = ? AND is_available = 1 AND is_available_today = 1`,
        )
          .bind(item.menuItemId, vendorId)
          .first<{ id: string; name: string; price_paise: number; stock_qty: number; is_auto_stock: number }>();

        if (!menuRow) {
          throw new AppHttpError(404, 'ITEM_NOT_FOUND', 'Item Unavailable', 'One or more menu items are unavailable.');
        }

        const isAutoStock = Number(menuRow.is_auto_stock ?? 0) === 1;
        let lockId = '';
        if (!isAutoStock) {
          // Atomic conditional update prevents overselling under concurrent rush traffic
          const updateRes = await ctx.env.DB.prepare(
            `UPDATE menu_items SET stock_qty = stock_qty - ?, updated_at = ?
             WHERE id = ? AND stock_qty >= ?`,
          )
            .bind(qty, now, menuRow.id, qty)
            .run();

          if (!updateRes.meta.changes || updateRes.meta.changes === 0) {
            throw new AppHttpError(
              409,
              'INSUFFICIENT_STOCK',
              'Fresh Batch Selling Fast',
              `Only ${menuRow.stock_qty} left for ${menuRow.name}. Please adjust quantity.`,
            );
          }

          lockId = `lock_${crypto.randomUUID().slice(0, 12)}`;
          await ctx.env.DB.prepare(
            `INSERT INTO stock_locks (id, idempotency_key, menu_item_id, qty, status, expires_at, created_at)
             VALUES (?, ?, ?, ?, 'LOCKED', ?, ?)`,
          )
            .bind(lockId, ctx.idempotencyKey, menuRow.id, qty, expiresAt, now)
            .run();
        }

        lockedLines.push({
          lockId,
          menuItemId: menuRow.id,
          name: menuRow.name,
          qty,
          unitPricePaise: menuRow.price_paise,
          lineTotalPaise: menuRow.price_paise * qty,
        });
      }

      ctx.state.lockedLines = lockedLines;
      ctx.state.grossPaise = lockedLines.reduce((sum, l) => sum + l.lineTotalPaise, 0);
    },
    async compensate(ctx) {
      const lockedLines = (ctx.state.lockedLines as Array<{ lockId: string; menuItemId: string; qty: number }>) ?? [];
      const now = Date.now();
      for (const line of lockedLines) {
        if (!line.lockId) continue;
        await ctx.env.DB.batch([
          ctx.env.DB.prepare(`UPDATE stock_locks SET status = 'RELEASED' WHERE id = ? AND status = 'LOCKED'`).bind(line.lockId),
          ctx.env.DB.prepare(`UPDATE menu_items SET stock_qty = stock_qty + ?, updated_at = ? WHERE id = ? AND is_auto_stock = 0`).bind(
            line.qty,
            now,
            line.menuItemId,
          ),
        ]);
      }
    },
  },

  // Step 3: Anti-fraud, self-order block, progressive daily vendor slab & split reward calc
  FraudSlabAndDiscountCalc: {
    async execute(ctx, config) {
      const vendor = ctx.state.vendor as Record<string, unknown>;
      const grossPaise = Number(ctx.state.grossPaise ?? 0);
      const paymentMethod = String(ctx.payload.paymentMethod ?? 'RAZORPAY').toUpperCase();
      const redeemChahCoins = Boolean(ctx.payload.redeemChahCoins);
      const customerVpa = String(ctx.payload.customerVpa ?? '').trim().toLowerCase();
      const todayIst = getIstDateKey();
      const now = Date.now();

      // Anti-fraud: block vendor self-orders & VPA collusion
      if (config.enforceSelfOrderBlock !== false) {
        const userRow = await ctx.env.DB.prepare(`SELECT phone_hash FROM users WHERE id = ?`)
          .bind(ctx.userId)
          .first<{ phone_hash: string | null }>();

        if (
          String(vendor.owner_user_id) === ctx.userId ||
          (Boolean(userRow?.phone_hash) && userRow?.phone_hash === String(vendor.owner_phone_hash)) ||
          (customerVpa && customerVpa === String(vendor.payout_vpa).toLowerCase())
        ) {
          throw new AppHttpError(
            403,
            'SELF_ORDER_BLOCKED',
            'Anti-Fraud Guard Triggered',
            'Vendor owners cannot place discounted self-orders or use the payout VPA.',
          );
        }
      }

      // Load customer ChahPass membership + ChahCoins balance + prior order history at this Tapri
      const [walletRow, priorVendorOrdersRow, visitsRow] = await Promise.all([
        ctx.env.DB.prepare(`SELECT chahcoins_balance, chahpass_expires_at FROM wallets WHERE user_id = ? LIMIT 1`)
          .bind(ctx.userId)
          .first<{ chahcoins_balance: number; chahpass_expires_at: number }>(),
        ctx.env.DB.prepare(
          `SELECT COUNT(*) AS cnt FROM orders
           WHERE customer_id = ? AND vendor_id = ? AND status != 'CANCELLED'`,
        )
          .bind(ctx.userId, String(vendor.id))
          .first<{ cnt: number }>(),
        ctx.env.DB.prepare(
          `SELECT COUNT(*) AS cnt FROM orders
           WHERE customer_id = ? AND vendor_id = ? AND settlement_date = ? AND instant_discount_paise > 0`,
        )
          .bind(ctx.userId, String(vendor.id), todayIst)
          .first<{ cnt: number }>(),
      ]);

      // Max 2 discounted visits per user per vendor per day
      const maxVisits = Number(ctx.rules.max_discounted_visits_per_vendor_day ?? '2');
      const discountEligible = (visitsRow?.cnt ?? 0) < maxVisits && String(vendor.bypass_flag_status) !== 'FLAGGED_BYPASS';

      // 1. Instant Discount (Zero-Loss Balanced Model):
      //    - Active ChahPass member: 3% instant discount on orders >= ₹25 (capped at ₹10/order)
      //    - Non-ChahPass customer:
      //        * ₹25 to ₹49: 1% instant discount (up to ₹10 cap) so customer sees immediate savings
      //        * ₹50 to ₹74: earns 1 full ChahCoin (₹1.00) immediately
      //        * >= ₹75: gets BOTH 1% instant discount (up to ₹10 cap) AND ChahCoins
      const isChahPassActive = Number(walletRow?.chahpass_expires_at ?? 0) > now;
      const chahPassBps = Number(ctx.rules.chahpass_discount_bps ?? '300');
      const chahPassMaxPaise = Number(ctx.rules.chahpass_max_discount_paise ?? '1000');
      const nonPassBps = Math.max(0, Math.min(300, Number(ctx.rules.non_pass_instant_discount_bps ?? '100')));
      const nonPassMaxPaise = Math.max(0, Number(ctx.rules.non_pass_instant_max_paise ?? '1000'));
      const coinMinOrderPaise = Math.max(2500, Number(ctx.rules.chahcoin_min_order_paise ?? '5000'));
      const nonPassComboMinPaise = Math.max(coinMinOrderPaise, Number(ctx.rules.non_pass_combo_min_paise ?? '7500'));

      const chahPassBenefitPaise =
        discountEligible && isChahPassActive && grossPaise >= 2500
          ? Math.min(chahPassMaxPaise, Math.round((grossPaise * chahPassBps) / 10_000))
          : 0;
      const nonPassGetsInstant =
        discountEligible &&
        !isChahPassActive &&
        nonPassBps > 0 &&
        ((grossPaise >= 2500 && grossPaise < coinMinOrderPaise) || grossPaise >= nonPassComboMinPaise);
      const nonPassInstantPaise = nonPassGetsInstant
        ? Math.min(nonPassMaxPaise, Math.round((grossPaise * nonPassBps) / 10_000))
        : 0;
      const instantPromoPaise = chahPassBenefitPaise + nonPassInstantPaise;
      const afterInstantPaise = Math.max(100, grossPaise - instantPromoPaise);

      // 2. ChahCoins Loyalty Redemption (1 ChahCoin = ₹1.00, Same logic for ChahPass & Non-ChahPass):
      //    - Max 20% of customer's LEFT ChahCoins balance (at least 1 coin if balance >= 1)
      //    - Safety cap: max 15% of post-instant-discount payable
      const coinValuePaise = Math.max(10, Number(ctx.rules.chahcoin_value_paise ?? '100'));
      const walletCoins = Number(walletRow?.chahcoins_balance ?? 0);
      let chahCoinsRedeemed = 0;
      if (redeemChahCoins && walletCoins > 0 && grossPaise >= 2500) {
        const maxBalancePct = Math.max(1, Math.min(50, Number(ctx.rules.chahcoins_redeem_balance_pct ?? '20')));
        const maxOrderPct = Math.max(5, Math.min(30, Number(ctx.rules.chahcoins_redeem_max_order_pct ?? '15')));
        const maxCoinsByLeftBalance = Math.max(1, Math.floor((walletCoins * maxBalancePct) / 100));
        const maxCoinsByOrderCap = Math.floor(((afterInstantPaise * maxOrderPct) / 100) / coinValuePaise);
        const maxCoinsLeavingMinPay = Math.max(0, Math.floor((afterInstantPaise - 100) / coinValuePaise));
        chahCoinsRedeemed = Math.max(0, Math.min(walletCoins, maxCoinsByLeftBalance, maxCoinsByOrderCap, maxCoinsLeavingMinPay));
      }
      const chahCoinsDiscountPaise = chahCoinsRedeemed * coinValuePaise;
      const instantDiscountPaise = Math.min(grossPaise - 100, instantPromoPaise + chahCoinsDiscountPaise);

      // 3. Clear ChahCoins Earning: 1 ChahCoin (₹1.00) per ₹50 on orders >= ₹50 (e.g. ₹50 -> 1 coin, ₹100 -> 2 coins)
      const chahCoinsEarned = grossPaise >= coinMinOrderPaise ? Math.floor(grossPaise / coinMinOrderPaise) : 0;

      // Anti-Bypass Vendor-Friendly Commission:
      // - New customer discovery order at this Tapri: 8%
      // - Repeat customer order at same Tapri: 2% low-friction fee (stops vendor UPI bypass!)
      // - Golden Kulhad reward active: 0%
      const currentDailyCount = String(vendor.daily_count_date) === todayIst ? Number(vendor.daily_order_count ?? 0) : 0;
      const nextOrderIndex = currentDailyCount + 1;
      const isRepeatCustomerAtVendor = (priorVendorOrdersRow?.cnt ?? 0) > 0;
      let commissionSlabBps = isRepeatCustomerAtVendor
        ? Number(ctx.rules.repeat_order_commission_bps ?? '200')
        : Number(ctx.rules.discovery_order_commission_bps ?? '800');

      if (Number(vendor.zero_commission_until ?? 0) > now) {
        commissionSlabBps = 0;
      }

      const commissionPaise = Math.round((grossPaise * commissionSlabBps) / 10_000);
      const gstOnCommissionPaise = Math.round((commissionPaise * 18) / 100);
      const rewardPoolPaise = Math.round((grossPaise * Number(ctx.rules.reward_pool_bps ?? '100')) / 10_000);
      const payableByCustomerPaise = Math.max(100, grossPaise - instantDiscountPaise);
      // UPI Intent orders under ₹2,000 carry 0% MDR
      const gatewayFeePaise = paymentMethod === 'RAZORPAY' && payableByCustomerPaise >= 200_000 ? Math.round((payableByCustomerPaise * 200) / 10_000) : 0;
      const vendorNetPayablePaise = Math.max(0, grossPaise - commissionPaise - gstOnCommissionPaise);
      const platformNetProfitPaise = commissionPaise - instantPromoPaise - chahCoinsDiscountPaise - rewardPoolPaise - gatewayFeePaise;

      ctx.state.pricing = {
        grossPaise,
        instantDiscountPaise,
        instantPromoPaise: Math.min(instantDiscountPaise, instantPromoPaise),
        chahCoinsDiscountPaise: Math.min(instantDiscountPaise, chahCoinsDiscountPaise),
        chahCoinsRedeemed,
        payableByCustomerPaise,
        chahCoinsEarned,
        commissionSlabBps,
        commissionPaise,
        gstOnCommissionPaise,
        rewardPoolPaise,
        gatewayFeePaise,
        vendorNetPayablePaise,
        platformNetProfitPaise,
        settlementDate: todayIst,
        nextDailyCount: nextOrderIndex,
      };
    },
  },

  // Step 4: Direct Razorpay UPI HMAC-SHA256 verification + atomic ChahCoins redemption (0% RBI PPI risk)
  RazorpayOrWalletVerify: {
    async execute(ctx) {
      const paymentMethod = String(ctx.payload.paymentMethod ?? 'RAZORPAY').toUpperCase();
      const pricing = ctx.state.pricing as Record<string, number>;
      const chahCoinsRedeemed = Number(pricing.chahCoinsRedeemed ?? 0);
      const now = Date.now();

      if (paymentMethod === 'CHAH_WALLET') {
        throw new AppHttpError(
          410,
          'WALLET_CASH_DISABLED',
          'Pay Directly via UPI + ChahPass',
          'For 100% RBI compliance, cash wallet loads are replaced with 0%-fee Razorpay UPI + ChahPass & ChahCoins discounts.',
        );
      }

      const supportedMethods = new Set(['RAZORPAY', 'UPI_INTENT', 'PHONEPE_UPI', 'CASHFREE_UPI', 'RAZORPAY_UPI_INTENT']);
      if (!supportedMethods.has(paymentMethod)) {
        throw new AppHttpError(400, 'UNSUPPORTED_PAYMENT_METHOD', 'Unsupported Payment Method', `Payment method ${paymentMethod} is not supported.`);
      }

      const razorpayOrderId = String(ctx.payload.razorpayOrderId ?? '').trim();
      const razorpayPaymentId = String(ctx.payload.razorpayPaymentId ?? '').trim();
      const razorpaySignature = String(ctx.payload.razorpaySignature ?? '').trim();
      const serverVerifiedPayment = Boolean(ctx.payload.serverVerifiedPayment);

      if (!razorpayOrderId || !razorpayPaymentId || (!serverVerifiedPayment && !razorpaySignature)) {
        throw new AppHttpError(400, 'MISSING_RAZORPAY_PROOF', 'Payment Verification Required', 'Complete UPI Checkout first.');
      }
      if (!serverVerifiedPayment) {
        const secret = ctx.env.RAZORPAY_KEY_SECRET;
        if (!secret) {
          throw new AppHttpError(503, 'RAZORPAY_NOT_CONFIGURED', 'Payment Gateway Unconfigured', 'Configure RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.');
        }

        const expected = await hmacSha256Hex(secret, `${razorpayOrderId}|${razorpayPaymentId}`);
        if (!constantTimeEqual(expected, razorpaySignature)) {
          throw new AppHttpError(400, 'INVALID_RAZORPAY_SIGNATURE', 'Payment Verification Failed', 'HMAC-SHA256 payment signature mismatch.');
        }
      }

      // Prevent payment proof replay across orders
      const replay = await ctx.env.DB.prepare(`SELECT id FROM orders WHERE razorpay_payment_id = ? LIMIT 1`)
        .bind(razorpayPaymentId)
        .first<{ id: string }>();
      if (replay) {
        throw new AppHttpError(409, 'DUPLICATE_PAYMENT_PROOF', 'Payment Already Used', 'This Razorpay payment ID has already been applied to an order.');
      }

      // Align stored order final paid amount & discount/coin breakdown with the exact UPI/PG transaction value charged
      const pendingCheckout = await ctx.env.DB.prepare(
        `SELECT amount_paise, payload_json FROM pending_razorpay_checkouts WHERE razorpay_order_id = ? LIMIT 1`,
      )
        .bind(razorpayOrderId)
        .first<{ amount_paise: number; payload_json: string | null }>()
        .catch(() => null);
      const chargedPaise = Number(pendingCheckout?.amount_paise ?? 0);
      const grossPaise = Number(pricing.grossPaise ?? 0);
      let effectiveCoinsRedeemed = chahCoinsRedeemed;

      if (chargedPaise >= 100 && grossPaise > 0 && chargedPaise <= grossPaise) {
        const reconciledDiscountPaise = Math.max(0, grossPaise - chargedPaise);
        const coinVal = Math.max(10, Number(ctx.rules.chahcoin_value_paise ?? '100'));
        if (effectiveCoinsRedeemed === 0 && reconciledDiscountPaise > 0 && pendingCheckout?.payload_json) {
          try {
            const savedIntent = JSON.parse(pendingCheckout.payload_json) as Record<string, unknown>;
            const expectedCoins = Math.max(0, Math.floor(Number(savedIntent.expectedCoinsRedeemed ?? 0)));
            const wantRedeem = Boolean(ctx.payload.redeemChahCoins ?? savedIntent.redeemChahCoins);
            if (wantRedeem && expectedCoins > 0) {
              effectiveCoinsRedeemed = Math.min(expectedCoins, Math.floor(reconciledDiscountPaise / coinVal));
              pricing.chahCoinsRedeemed = effectiveCoinsRedeemed;
            }
          } catch {
            // ignore malformed JSON
          }
        }
        const reconciledCoinsDiscPaise = Math.min(reconciledDiscountPaise, effectiveCoinsRedeemed * coinVal);
        const reconciledPromoPaise = Math.max(0, reconciledDiscountPaise - reconciledCoinsDiscPaise);
        pricing.payableByCustomerPaise = chargedPaise;
        pricing.instantDiscountPaise = reconciledDiscountPaise;
        pricing.chahCoinsDiscountPaise = reconciledCoinsDiscPaise;
        pricing.instantPromoPaise = reconciledPromoPaise;
        pricing.platformNetProfitPaise =
          Number(pricing.commissionPaise ?? 0) -
          reconciledPromoPaise -
          reconciledCoinsDiscPaise -
          Number(pricing.rewardPoolPaise ?? 0) -
          Number(pricing.gatewayFeePaise ?? 0);
      }

      if (effectiveCoinsRedeemed > 0) {
        const coinRes = await ctx.env.DB.prepare(
          `UPDATE wallets SET chahcoins_balance = chahcoins_balance - ?, updated_at = ?
           WHERE user_id = ? AND chahcoins_balance >= ?`,
        )
          .bind(effectiveCoinsRedeemed, now, ctx.userId, effectiveCoinsRedeemed)
          .run();
        if (!coinRes.meta.changes || coinRes.meta.changes === 0) {
          throw new AppHttpError(409, 'INSUFFICIENT_CHAHCOINS', 'ChahCoins Changed', 'Not enough ChahCoins available for redemption. Please retry.');
        }
        ctx.state.chahCoinsDebited = effectiveCoinsRedeemed;
      }

      // Auto-capture Razorpay payment if still in 'authorized' state so instant refunds never fail with 400
      await ensureRazorpayPaymentCaptured(ctx.env, razorpayPaymentId).catch(() => null);

      ctx.state.razorpayOrderId = razorpayOrderId;
      ctx.state.razorpayPaymentId = razorpayPaymentId;
    },
    async compensate(ctx) {
      const coins = Number(ctx.state.chahCoinsDebited ?? 0);
      if (coins > 0) {
        await ctx.env.DB.prepare(`UPDATE wallets SET chahcoins_balance = chahcoins_balance + ?, updated_at = ? WHERE user_id = ?`)
          .bind(coins, Date.now(), ctx.userId)
          .run();
      }
    },
  },

  // Step 5: Generate 4-char HungerBox Digital Pickup Token & persist immutable order
  PickupTokenGenerate: {
    async execute(ctx, config) {
      const vendor = ctx.state.vendor as Record<string, unknown>;
      const pricing = ctx.state.pricing as Record<string, number | string>;
      const lockedLines = ctx.state.lockedLines as Array<{
        lockId: string;
        menuItemId: string;
        name: string;
        qty: number;
        unitPricePaise: number;
        lineTotalPaise: number;
      }>;

      const rzpPayId = ((ctx.state.razorpayPaymentId as string | undefined) ?? '').trim();
      const rzpOrdId = ((ctx.state.razorpayOrderId as string | undefined) ?? '').trim();
      if (rzpPayId || rzpOrdId) {
        const existingBeforeInsert = await ctx.env.DB.prepare(
          `SELECT id FROM orders
           WHERE (razorpay_payment_id IS NOT NULL AND razorpay_payment_id = ?)
              OR (razorpay_order_id IS NOT NULL AND razorpay_order_id = ?)
           LIMIT 1`,
        )
          .bind(rzpPayId || '__none__', rzpOrdId || '__none__')
          .first<{ id: string }>();
        if (existingBeforeInsert) {
          throw new AppHttpError(409, 'DUPLICATE_PAYMENT_PROOF', 'Payment Already Used', 'This Razorpay payment ID has already been applied to an order.');
        }
      }

      const prefixPool = String(config.prefixPool ?? 'ABCDEFGHJKLMNPQRSTUVWXYZ');
      const letter = prefixPool[Math.floor(Math.random() * prefixPool.length)];
      const num = String((Number(pricing.nextDailyCount) % 90) + 10);
      const tokenCode = `${letter}${num}`;
      const orderId = `ord_${crypto.randomUUID().slice(0, 12)}`;
      const now = Date.now();

      const statements: D1PreparedStatement[] = [
        ctx.env.DB.prepare(
          `INSERT INTO orders
           (id, idempotency_key, customer_id, vendor_id, zone_id, order_mode, pickup_slot_minutes, token_code, status,
            payment_method, payment_status, razorpay_order_id, razorpay_payment_id, customer_vpa,
            gross_paise, instant_discount_paise, customer_paid_paise, instant_promo_paise, chahcoins_discount_paise,
            referral_cost_paise, chahcoins_earned, chahcoins_redeemed, commission_slab_bps,
            commission_paise, gst_on_commission_paise, reward_pool_paise, gateway_fee_paise,
            vendor_net_payable_paise, platform_net_profit_paise, settlement_date,
            pickup_lat, pickup_lng, pickup_address, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'NEW', ?, 'PAID', ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        ).bind(
          orderId,
          ctx.idempotencyKey,
          ctx.userId,
          String(vendor.id),
          String(vendor.zone_id),
          String(ctx.state.effectiveOrderMode ?? 'PREORDER'),
          Number(ctx.state.pickupSlotMinutes ?? 0),
          tokenCode,
          'RAZORPAY',
          (ctx.state.razorpayOrderId as string | undefined) ?? null,
          (ctx.state.razorpayPaymentId as string | undefined) ?? null,
          String(ctx.payload.customerVpa ?? '') || null,
          Number(pricing.grossPaise),
          Number(pricing.instantDiscountPaise),
          Number(pricing.payableByCustomerPaise ?? Math.max(0, Number(pricing.grossPaise) - Number(pricing.instantDiscountPaise))),
          Number(pricing.instantPromoPaise ?? 0),
          Number(pricing.chahCoinsDiscountPaise ?? 0),
          Number(pricing.chahCoinsEarned),
          Number(pricing.chahCoinsRedeemed ?? 0),
          Number(pricing.commissionSlabBps),
          Number(pricing.commissionPaise),
          Number(pricing.gstOnCommissionPaise),
          Number(pricing.rewardPoolPaise),
          Number(pricing.gatewayFeePaise),
          Number(pricing.vendorNetPayablePaise),
          Number(pricing.platformNetProfitPaise),
          String(pricing.settlementDate),
          Number(vendor.lat ?? 0),
          Number(vendor.lng ?? 0),
          String(vendor.address ?? ''),
          now,
          now,
        ),
        ctx.env.DB.prepare(
          `UPDATE vendors SET daily_order_count = ?, daily_count_date = ? WHERE id = ?`,
        ).bind(Number(pricing.nextDailyCount), String(pricing.settlementDate), String(vendor.id)),
      ];

      for (const line of lockedLines) {
        statements.push(
          ctx.env.DB.prepare(
            `INSERT INTO order_items (id, order_id, menu_item_id, item_name, qty, unit_price_paise, line_total_paise)
             VALUES (?, ?, ?, ?, ?, ?, ?)`,
          ).bind(`oi_${crypto.randomUUID().slice(0, 12)}`, orderId, line.menuItemId, line.name, line.qty, line.unitPricePaise, line.lineTotalPaise),
        );
        statements.push(
          ctx.env.DB.prepare(`UPDATE stock_locks SET status = 'COMMITTED' WHERE id = ?`).bind(line.lockId),
        );
      }

      await ctx.env.DB.batch(statements);
      ctx.state.orderId = orderId;
      ctx.state.tokenCode = tokenCode;
      ctx.state.itemsSummary = lockedLines.map((l) => `${l.qty}x ${l.name}`).join(', ').slice(0, 120);
    },
    async compensate(ctx) {
      const orderId = ctx.state.orderId as string | undefined;
      if (orderId) {
        await ctx.env.DB.prepare(`UPDATE orders SET status = 'CANCELLED', updated_at = ? WHERE id = ?`)
          .bind(Date.now(), orderId)
          .run();
      }
    },
  },

  // Step 6: Fair Leaderboard & Free Cup Progress
  // - ChahSamrat (Customer): 5 pts per ₹10 spent (min 2 pts on any paid order) + 2 streak pts -> never 0 on valid orders!
  // - Golden Kulhad (Vendor): 10 base + round(hygiene/20) + round(foodRating) per verified order (~15-20 pts/order)
  LeaderboardAndCupCredit: {
    async execute(ctx, config) {
      const vendor = ctx.state.vendor as Record<string, unknown>;
      const pricing = ctx.state.pricing as Record<string, number>;
      const monthKey = getIstMonthKey();
      const pointsPer10Inr = Number(config.pointsPer10Inr ?? 5);
      const customerPointsEarned = Math.max(2, Math.floor(pricing.grossPaise / 1000) * pointsPer10Inr) + 2;
      const vendorHygiene = Math.max(0, Math.min(100, Number(vendor.hygiene_score ?? 90)));
      const vendorRating = Math.max(1, Math.min(5, Number(vendor.rating ?? 4.5)));
      const vendorScoreDelta = 10 + Math.round(vendorHygiene / 20) + Math.round(vendorRating);
      const now = Date.now();

      await ctx.env.DB.batch([
        ctx.env.DB.prepare(
          `UPDATE wallets SET chahcoins_balance = chahcoins_balance + ?, streak_count = streak_count + 1, updated_at = ?
           WHERE user_id = ?`,
        ).bind(pricing.chahCoinsEarned, now, ctx.userId),
        ctx.env.DB.prepare(
          `INSERT INTO monthly_customer_scores (month_key, zone_id, user_id, display_name, verified_orders, streak_days, points)
           VALUES (?, ?, ?, ?, 1, 1, ?)
           ON CONFLICT (month_key, zone_id, user_id) DO UPDATE SET
             verified_orders = verified_orders + 1,
             streak_days = streak_days + 1,
             points = points + excluded.points`,
        ).bind(monthKey, String(vendor.zone_id), ctx.userId, ctx.userName, customerPointsEarned),
        ctx.env.DB.prepare(
          `INSERT INTO monthly_vendor_scores (month_key, zone_id, vendor_id, vendor_name, verified_orders, hygiene_score, freshness_sla_pct, score)
           VALUES (?, ?, ?, ?, 1, ?, 98, ?)
           ON CONFLICT (month_key, zone_id, vendor_id) DO UPDATE SET
             verified_orders = verified_orders + 1,
             hygiene_score = excluded.hygiene_score,
             score = score + excluded.score`,
        ).bind(monthKey, String(vendor.zone_id), String(vendor.id), String(vendor.name), vendorHygiene, vendorScoreDelta),
        ctx.env.DB.prepare(
          `INSERT INTO vendor_engagement_events (id, vendor_id, user_id, event_type, distance_meters, created_at)
           VALUES (?, ?, ?, 'PAID_ORDER', ?, ?)`,
        ).bind(`eng_${crypto.randomUUID().slice(0, 12)}`, String(vendor.id), ctx.userId, Number(ctx.state.distanceMeters ?? 0), now),
      ]);
    },
  },

  // Step 7: Post EOD Settlement Ledger + Durable Object WebSocket push + async Resend email receipt
  AsyncReceiptSettlementAndWS: {
    async execute(ctx, config) {
      const vendor = ctx.state.vendor as Record<string, unknown>;
      const pricing = ctx.state.pricing as Record<string, number | string>;
      const orderId = String(ctx.state.orderId);
      const tokenCode = String(ctx.state.tokenCode);
      const now = Date.now();

      // Credit vendor's unsettled EOD ledger (settled nightly at 11:30 PM IST)
      await ctx.env.DB.prepare(
        `INSERT INTO vendor_settlement_ledger
         (id, vendor_id, order_id, settlement_date, entry_type, gross_paise, commission_paise, gst_paise, net_delta_paise, settlement_status, created_at)
         VALUES (?, ?, ?, ?, 'ORDER_PAYABLE', ?, ?, ?, ?, 'PENDING', ?)`,
      )
        .bind(
          `vsl_${crypto.randomUUID().slice(0, 12)}`,
          String(vendor.id),
          orderId,
          String(pricing.settlementDate),
          Number(pricing.grossPaise),
          Number(pricing.commissionPaise),
          Number(pricing.gstOnCommissionPaise),
          Number(pricing.vendorNetPayablePaise),
          now,
        )
        .run();

      // Non-blocking WebSocket push, high-priority FCM background push for vendor & customer, and KV invalidation
      const grossPaise = Number(pricing.grossPaise ?? 0);
      const itemsSummary = String(ctx.state.itemsSummary ?? 'New Prepaid Order');
      const ownerUserId = String(vendor.owner_user_id ?? '');
      const vendorName = String(vendor.name ?? 'Tapri Counter');
      ctx.executionCtx.waitUntil(
        Promise.all([
          ctx.env.CACHE_KV.delete(`menu:${String(vendor.id)}`),
          broadcastToVendorBoard(ctx.env, String(vendor.id), {
            type: 'NEW_ORDER_TOKEN',
            orderId,
            tokenCode,
            status: 'NEW',
            customerName: ctx.userName.split(' ')[0] || 'Customer',
            grossPaise,
            createdAt: now,
          }),
          ownerUserId
            ? sendFcmPushToUser(ctx.env, ownerUserId, 'VENDOR', {
                title: `Payment Received • #${tokenCode} (₹${(grossPaise / 100).toFixed(grossPaise % 100 === 0 ? 0 : 2)})`,
                body: `${itemsSummary} • Tap to start preparing`,
                channelId: 'chah_vendor_orders',
                type: 'NEW_ORDER',
                orderId,
                tokenCode,
                status: 'NEW',
                vendorId: String(vendor.id),
                amountPaise: grossPaise,
              })
            : Promise.resolve(),
          sendFcmPushToUser(ctx.env, ctx.userId, 'CUSTOMER', {
            title: `Order #${tokenCode} Confirmed!`,
            body: `Paid to ${vendorName} (${itemsSummary}). Live status & pickup QR active.`,
            channelId: 'chah_customer_updates_v2',
            type: 'ORDER_STATUS',
            orderId,
            tokenCode,
            status: 'NEW',
            vendorId: String(vendor.id),
            amountPaise: grossPaise,
          }),
        ]),
      );
    },
  },

  // Cash wallet top-up retired to keep 0% RBI PPI compliance risk — use ChahPass Membership (/api/v1/chahpass/activate)
  WalletTopupCredit: {
    async execute() {
      throw new AppHttpError(
        410,
        'WALLET_CASH_DISABLED',
        'Use ChahPass Membership Instead',
        'Cash wallet loads are disabled for 0% RBI PPI compliance risk. Activate ChahPass (₹99/month) via Direct UPI for ₹5 off every order.',
      );
    },
  },

  VendorReferralBonus: {
    async execute(ctx, config) {
      const amountPaise = Number(ctx.state.topupAmountPaise ?? 0);
      const minQualifying = Number(config.minQualifyingTopupPaise ?? 30000);
      if (amountPaise < minQualifying) return;

      const user = await ctx.env.DB.prepare(
        `SELECT referred_by_vendor_id, referral_bonus_paid FROM users WHERE id = ?`,
      )
        .bind(ctx.userId)
        .first<{ referred_by_vendor_id: string | null; referral_bonus_paid: number }>();

      const referringVendorId = user?.referred_by_vendor_id || String(ctx.payload.referringVendorId ?? '');
      if (!referringVendorId || user?.referral_bonus_paid === 1) return;

      const bonusPaise = Number(ctx.rules.vendor_wallet_referral_bonus_paise ?? '2000');
      const now = Date.now();
      await ctx.env.DB.batch([
        ctx.env.DB.prepare(
          `UPDATE users SET referred_by_vendor_id = ?, referral_bonus_paid = 1, updated_at = ?
           WHERE id = ? AND referral_bonus_paid = 0`,
        ).bind(referringVendorId, now, ctx.userId),
        ctx.env.DB.prepare(
          `INSERT INTO vendor_settlement_ledger
           (id, vendor_id, order_id, settlement_date, entry_type, gross_paise, commission_paise, gst_paise, net_delta_paise, settlement_status, created_at)
           VALUES (?, ?, NULL, ?, 'REFERRAL_BONUS', 0, 0, 0, ?, 'PENDING', ?)`,
        ).bind(`vsl_${crypto.randomUUID().slice(0, 12)}`, referringVendorId, getIstDateKey(now), bonusPaise, now),
      ]);
      ctx.state.vendorReferralBonusAwardedPaise = bonusPaise;
    },
  },

  FreshBatchBroadcast: {
    async execute(ctx, config) {
      const vendorId = String(ctx.payload.vendorId ?? '');
      const itemName = String(ctx.payload.itemName ?? 'Fresh Samosa').trim().slice(0, 80) || 'Fresh Samosa';
      const rawQty = ctx.payload.batchQty == null ? 0 : Math.floor(Number(ctx.payload.batchQty));
      const batchQty = Number.isFinite(rawQty) && rawQty > 0 ? Math.min(200, rawQty) : 0;
      const vendor = await ctx.env.DB.prepare(`SELECT id, zone_id, pincode, name FROM vendors WHERE id = ? AND owner_user_id = ?`)
        .bind(vendorId, ctx.userId)
        .first<{ id: string; zone_id: string; pincode: string | null; name: string }>();
      if (!vendor) {
        throw new AppHttpError(403, 'VENDOR_OWNERSHIP_REQUIRED', 'Forbidden', 'Only the verified tapri owner can broadcast a Fresh Batch.');
      }

      const now = Date.now();
      const ttlMin = Number(config.ttlMinutes ?? 20);
      const alertId = `fb_${crypto.randomUUID().slice(0, 12)}`;
      const message =
        batchQty > 0
          ? `${vendor.name}: ${batchQty} piping hot ${itemName} just out of the kadhai!`
          : `${vendor.name}: Fresh ${itemName} available now!`;

      await ctx.env.DB.prepare(
        `INSERT INTO fresh_batch_alerts (id, vendor_id, zone_id, item_name, batch_qty, message, created_at, expires_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      )
        .bind(alertId, vendor.id, vendor.zone_id, itemName, batchQty, message, now, now + ttlMin * 60_000)
        .run();

      ctx.executionCtx.waitUntil(
        Promise.all([
          ctx.env.CACHE_KV.delete(`vendors:${vendor.zone_id}`),
          vendor.pincode ? ctx.env.CACHE_KV.delete(`vendors:${vendor.zone_id}:${vendor.pincode}`) : Promise.resolve(),
          broadcastToVendorBoard(ctx.env, vendor.id, {
            type: 'FRESH_BATCH_ALERT',
            alertId,
            vendorId: vendor.id,
            vendorName: vendor.name,
            itemName,
            batchQty,
            message,
            createdAt: now,
          }),
          sendFcmPushToZoneCustomers(ctx.env, vendor.zone_id, {
            title: batchQty > 0 ? `${vendor.name}: ${batchQty} Hot ${itemName}!` : `Fresh Batch at ${vendor.name}!`,
            body: message,
            channelId: 'chah_fresh_batches',
            type: 'FRESH_BATCH_ALERT',
            vendorId: vendor.id,
          }),
        ]),
      );

      ctx.state.alertId = alertId;
      ctx.state.alertMessage = message;
    },
  },

  // --- TRG_ORDER_CANCEL_REFUND Handlers ---
  CancelEligibilityCheck: {
    async execute(ctx) {
      const orderId = String(ctx.payload.orderId ?? '').trim();
      if (!orderId) {
        throw new AppHttpError(400, 'ORDER_ID_REQUIRED', 'Order Required', 'Provide orderId to cancel.');
      }
      const order = await ctx.env.DB.prepare(
        `SELECT o.*, v.owner_user_id, v.name AS vendor_name
         FROM orders o JOIN vendors v ON v.id = o.vendor_id
         WHERE o.id = ? LIMIT 1`,
      )
        .bind(orderId)
        .first<Record<string, unknown>>();
      if (!order) {
        throw new AppHttpError(404, 'ORDER_NOT_FOUND', 'Order Not Found', 'Order does not exist.');
      }
      const isCustomer = String(order.customer_id) === ctx.userId;
      const isVendorOwner = String(order.owner_user_id) === ctx.userId || ctx.roles.includes('OPS_ADMIN');
      if (!isCustomer && !isVendorOwner) {
        throw new AppHttpError(403, 'FORBIDDEN', 'Forbidden', 'You cannot cancel this order.');
      }
      const currentStatus = String(order.status);
      if (isCustomer && !isVendorOwner && currentStatus !== 'NEW') {
        throw new AppHttpError(
          409,
          'CANNOT_CANCEL_IN_PROGRESS',
          'Order Already Preparing',
          'Orders can only be cancelled by the customer before preparation starts.',
        );
      }
      if (currentStatus === 'SERVED' || currentStatus === 'CANCELLED') {
        throw new AppHttpError(409, 'ORDER_FINALIZED', 'Order Finalized', `Order is already ${currentStatus}.`);
      }
      ctx.state.cancelOrder = order;
      ctx.state.cancelByVendor = isVendorOwner;
    },
  },

  CancelRazorpayRefund: {
    async execute(ctx) {
      const order = ctx.state.cancelOrder as Record<string, unknown>;
      const isVendorOwner = Boolean(ctx.state.cancelByVendor);
      const paidPaise = Math.max(0, Number(order.gross_paise ?? 0) - Number(order.instant_discount_paise ?? 0));
      const razorpayPaymentId = String(order.razorpay_payment_id ?? '').trim();
      let refundId: string | null = null;
      let refundedPaise = paidPaise;
      if (razorpayPaymentId && paidPaise > 0) {
        const refund = await createRazorpayRefund(
          ctx.env,
          razorpayPaymentId,
          paidPaise,
          isVendorOwner ? 'Cancelled by Tapri Vendor' : 'Cancelled by Customer before prep',
        );
        refundId = refund.refundId;
        refundedPaise = refund.refundedPaise;
      }
      ctx.state.refundId = refundId;
      ctx.state.refundedPaise = refundedPaise;
    },
  },

  CancelRestoreStockCoins: {
    async execute(ctx) {
      const order = ctx.state.cancelOrder as Record<string, unknown>;
      const orderId = String(order.id);
      const refundId = (ctx.state.refundId as string | null) ?? null;
      const now = Date.now();
      const orderItems = await ctx.env.DB.prepare(`SELECT menu_item_id, qty FROM order_items WHERE order_id = ?`)
        .bind(orderId)
        .all<{ menu_item_id: string; qty: number }>();

      const isVendorCancel = Boolean(ctx.state.cancelByVendor);
      const cancelReason = isVendorCancel ? 'Cancelled by vendor' : 'Cancelled by customer';
      const stmts: D1PreparedStatement[] = [
        ctx.env.DB.prepare(
          `UPDATE orders
           SET status = 'CANCELLED',
               payment_status = 'REFUNDED',
               refund_id = ?,
               commission_paise = 0,
               gst_on_commission_paise = 0,
               vendor_net_payable_paise = 0,
               reward_pool_paise = 0,
               referral_cost_paise = 0,
               platform_net_profit_paise = -COALESCE(gateway_fee_paise, 0),
               cancel_reason = COALESCE(cancel_reason, ?),
               updated_at = ?
           WHERE id = ?`,
        ).bind(refundId, cancelReason, now, orderId),
        ctx.env.DB.prepare(`UPDATE vendor_settlement_ledger SET settlement_status = 'VOIDED' WHERE order_id = ?`)
          .bind(orderId),
      ];
      const redeemedCoins = Number(order.chahcoins_redeemed ?? 0);
      const earnedCoins = Number(order.chahcoins_earned ?? 0);
      const netCoinAdjust = redeemedCoins - earnedCoins;
      if (netCoinAdjust !== 0) {
        stmts.push(
          ctx.env.DB.prepare(`UPDATE wallets SET chahcoins_balance = MAX(0, chahcoins_balance + ?), updated_at = ? WHERE user_id = ?`)
            .bind(netCoinAdjust, now, String(order.customer_id)),
        );
      }
      // Roll back leaderboard points for cancelled order so cancels never inflate scores
      const orderMonthKey = String(order.settlement_date ?? '').slice(0, 7) || getIstMonthKey(now);
      const customerPtsRollback = Math.max(2, Math.floor(Number(order.gross_paise ?? 0) / 1000) * 5) + 2;
      stmts.push(
        ctx.env.DB.prepare(
          `UPDATE monthly_customer_scores
           SET verified_orders = MAX(0, verified_orders - 1),
               points = MAX(0, points - ?)
           WHERE month_key = ? AND zone_id = ? AND user_id = ?`,
        ).bind(customerPtsRollback, orderMonthKey, String(order.zone_id ?? ''), String(order.customer_id)),
        ctx.env.DB.prepare(
          `UPDATE monthly_vendor_scores
           SET verified_orders = MAX(0, verified_orders - 1),
               score = MAX(0, score - 18)
           WHERE month_key = ? AND zone_id = ? AND vendor_id = ?`,
        ).bind(orderMonthKey, String(order.zone_id ?? ''), String(order.vendor_id)),
      );
      for (const item of orderItems.results ?? []) {
        stmts.push(
          ctx.env.DB.prepare(`UPDATE menu_items SET stock_qty = stock_qty + ?, updated_at = ? WHERE id = ? AND is_auto_stock = 0`)
            .bind(item.qty, now, item.menu_item_id),
        );
      }
      await ctx.env.DB.batch(stmts);
      ctx.state.cancelledAt = now;
    },
  },

  CancelLedgerAndBroadcast: {
    async execute(ctx) {
      const order = ctx.state.cancelOrder as Record<string, unknown>;
      const now = Number(ctx.state.cancelledAt ?? Date.now());
      const tokenCode = String(order.token_code ?? '');
      const vendorName = String(order.vendor_name ?? 'Tapri Counter');
      const isByVendor = Boolean(ctx.state.cancelByVendor);
      const refundId = (ctx.state.refundId as string | null) ?? null;
      ctx.executionCtx.waitUntil(
        Promise.all([
          ctx.env.CACHE_KV.delete(`menu:${String(order.vendor_id)}`),
          broadcastToVendorBoard(ctx.env, String(order.vendor_id), {
            type: 'ORDER_STATUS_CHANGED',
            orderId: String(order.id),
            tokenCode,
            status: 'CANCELLED',
            updatedAt: now,
          }),
          sendFcmPushToUser(ctx.env, String(order.customer_id), 'CUSTOMER', {
            title: isByVendor ? `Order #${tokenCode} Cancelled by Tapri` : `Order #${tokenCode} Cancelled`,
            body: refundId
              ? `${vendorName} • Instant refund (${refundId}) initiated to your UPI account.`
              : `${vendorName} • Order cancelled & coins/refund updated.`,
            channelId: 'chah_customer_updates_v2',
            type: 'ORDER_CANCELLED_REFUND',
            orderId: String(order.id),
            tokenCode,
            status: 'CANCELLED',
            vendorId: String(order.vendor_id),
          }),
          !isByVendor && order.owner_user_id
            ? sendFcmPushToUser(ctx.env, String(order.owner_user_id), 'VENDOR', {
                title: `Order #${tokenCode} Cancelled by Customer`,
                body: `Stock has been restored to your counter.`,
                channelId: 'chah_vendor_orders',
                type: 'ORDER_STATUS',
                orderId: String(order.id),
                tokenCode,
                status: 'CANCELLED',
                vendorId: String(order.vendor_id),
              })
            : Promise.resolve(),
        ]),
      );
    },
  },

  // --- TRG_CHAHPASS_ACTIVATE Handlers ---
  ChahPassPaymentVerify: {
    async execute(ctx) {
      const rzpOrderId = String(ctx.payload.razorpayOrderId ?? '').trim();
      const rzpPaymentId = String(ctx.payload.razorpayPaymentId ?? '').trim();
      const rzpSignature = String(ctx.payload.razorpaySignature ?? '').trim();
      const isOpsManualGrant = Boolean(ctx.payload.opsManualGrant) && ctx.roles.includes('OPS_ADMIN');
      const serverVerifiedPayment = Boolean(ctx.payload.serverVerifiedPayment);

      if (!isOpsManualGrant) {
        if (!rzpOrderId || !rzpPaymentId || (!serverVerifiedPayment && !rzpSignature)) {
          throw new AppHttpError(400, 'MISSING_RAZORPAY_PROOF', 'Payment Required', 'Complete ₹99 Razorpay UPI checkout to activate ChahPass.');
        }
        if (!serverVerifiedPayment) {
          const secret = ctx.env.RAZORPAY_KEY_SECRET;
          if (!secret) {
            throw new AppHttpError(503, 'RAZORPAY_UNCONFIGURED', 'Payment Gateway Unconfigured', 'Set RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.');
          }
          const expected = await hmacSha256Hex(secret, `${rzpOrderId}|${rzpPaymentId}`);
          if (!constantTimeEqual(expected, rzpSignature)) {
            throw new AppHttpError(400, 'INVALID_RAZORPAY_SIGNATURE', 'Verification Failed', 'Razorpay HMAC-SHA256 payment signature mismatch.');
          }
        }
        const replay = await ctx.env.DB.prepare(`SELECT id FROM wallet_ledger_entries WHERE idempotency_key = ? LIMIT 1`)
          .bind(`chahpass_rzp_${rzpPaymentId}`)
          .first<{ id: string }>();
        if (replay) {
          throw new AppHttpError(409, 'DUPLICATE_PAYMENT_PROOF', 'Already Activated', 'This payment has already activated ChahPass.');
        }
      }
      ctx.state.chahPassRefId = isOpsManualGrant ? `ops_grant_${ctx.execId}` : rzpPaymentId;
      ctx.state.chahPassIdempotencyKey = isOpsManualGrant ? `chahpass_ops_${ctx.execId}` : `chahpass_rzp_${rzpPaymentId}`;
    },
  },

  ChahPassCreditValidity: {
    async execute(ctx, config) {
      const targetUserId = String(ctx.payload.targetUserId ?? ctx.userId);
      const validityDays = Math.max(1, Number(config.validityDays ?? 30));
      const bonusCoins = Math.max(0, Number(ctx.rules.chahpass_bonus_coins ?? config.bonusCoins ?? 5));
      const now = Date.now();
      const existingWallet = await ctx.env.DB.prepare(`SELECT chahpass_expires_at FROM wallets WHERE user_id = ? LIMIT 1`)
        .bind(targetUserId)
        .first<{ chahpass_expires_at: number }>();
      const prevExpiry = Number(existingWallet?.chahpass_expires_at ?? 0);
      const baseExpiry = Math.max(now, prevExpiry);
      const newExpiresAt = baseExpiry + validityDays * 24 * 60 * 60 * 1000;
      const refId = String(ctx.state.chahPassRefId ?? ctx.execId);
      const idempKey = String(ctx.state.chahPassIdempotencyKey ?? `chahpass_${ctx.execId}`);

      await ctx.env.DB.batch([
        ctx.env.DB.prepare(
          `INSERT INTO wallets (user_id, balance_paise, chahcoins_balance, streak_count, chahpass_expires_at, updated_at)
           VALUES (?, 0, ?, 0, ?, ?)
           ON CONFLICT(user_id) DO UPDATE SET
             chahcoins_balance = wallets.chahcoins_balance + ?,
             chahpass_expires_at = ?,
             updated_at = ?`,
        ).bind(targetUserId, bonusCoins, newExpiresAt, now, bonusCoins, newExpiresAt, now),
        ctx.env.DB.prepare(
          `INSERT INTO wallet_ledger_entries
           (id, user_id, idempotency_key, entry_type, delta_paise, delta_chahcoins, reference_id, description, created_at)
           VALUES (?, ?, ?, 'CHAHPASS', 0, ?, ?, ?, ?)`,
        ).bind(
          `wle_${crypto.randomUUID().slice(0, 12)}`,
          targetUserId,
          idempKey,
          bonusCoins,
          refId,
          `ChahPass ${validityDays}-Day Membership Activated (+${bonusCoins} Bonus ChahCoins)`,
          now,
        ),
      ]);
      ctx.state.chahPassPrevExpiry = prevExpiry;
      ctx.state.chahPassBonusCoins = bonusCoins;
      ctx.state.chahPassTargetUserId = targetUserId;
      ctx.state.chahPassExpiresAt = newExpiresAt;
    },
    async compensate(ctx) {
      const targetUserId = String(ctx.state.chahPassTargetUserId ?? '');
      if (!targetUserId) return;
      const prevExpiry = Number(ctx.state.chahPassPrevExpiry ?? 0);
      const bonusCoins = Number(ctx.state.chahPassBonusCoins ?? 0);
      await ctx.env.DB.prepare(
        `UPDATE wallets SET chahpass_expires_at = ?, chahcoins_balance = MAX(0, chahcoins_balance - ?), updated_at = ?
         WHERE user_id = ?`,
      )
        .bind(prevExpiry, bonusCoins, Date.now(), targetUserId)
        .run();
    },
  },

  // --- TRG_ORDER_SERVED Handlers ---
  OrderServeStatusUpdate: {
    async execute(ctx) {
      const orderId = String(ctx.payload.orderId ?? '').trim();
      const tokenCodeInput = String(ctx.payload.tokenCode ?? '').trim();
      if (!orderId) {
        throw new AppHttpError(400, 'ORDER_ID_REQUIRED', 'Order Required', 'Provide orderId to serve.');
      }
      const order = await ctx.env.DB.prepare(
        `SELECT o.id, o.customer_id, o.vendor_id, o.token_code, v.owner_user_id, v.name AS vendor_name
         FROM orders o JOIN vendors v ON v.id = o.vendor_id
         WHERE o.id = ? LIMIT 1`,
      )
        .bind(orderId)
        .first<{ id: string; customer_id: string; vendor_id: string; token_code: string; owner_user_id: string; vendor_name: string }>();

      if (!order || (order.owner_user_id !== ctx.userId && !ctx.roles.includes('OPS_ADMIN'))) {
        throw new AppHttpError(403, 'FORBIDDEN', 'Forbidden', 'You cannot modify this order.');
      }
      if (tokenCodeInput && tokenCodeInput.toUpperCase() !== order.token_code.toUpperCase()) {
        throw new AppHttpError(400, 'TOKEN_MISMATCH', 'Token Mismatch', 'Entered pickup token does not match this order.');
      }
      const now = Date.now();
      const serveRes = await ctx.env.DB.prepare(
        `UPDATE orders SET status = 'SERVED', updated_at = ? WHERE id = ? AND status != 'SERVED'`,
      )
        .bind(now, orderId)
        .run();
      ctx.state.orderId = order.id;
      ctx.state.tokenCode = order.token_code;
      ctx.state.servedVendorId = order.vendor_id;
      ctx.state.servedCustomerId = order.customer_id;
      ctx.state.servedVendorName = order.vendor_name;
      ctx.state.servedAt = now;

      if (serveRes.meta.changes && serveRes.meta.changes > 0) {
        const milestone = await processServedOrderMilestonesAndReferrals(ctx.env, order.id, ctx.rules).catch(() => ({
          kulhadMilestoneUnlocked: false,
          referralRewardSettled: false,
          referralSummary: undefined,
        }));
        ctx.state.kulhadMilestoneUnlocked = milestone.kulhadMilestoneUnlocked;
        ctx.state.referralRewardSettled = milestone.referralRewardSettled;
        if (milestone.referralSummary) ctx.state.referralSummary = milestone.referralSummary;
      }
    },
  },

  OrderServePostSync: {
    async execute(ctx) {
      const vendorId = String(ctx.state.servedVendorId ?? '');
      if (!vendorId) return;
      const orderId = String(ctx.state.orderId ?? '');
      const tokenCode = String(ctx.state.tokenCode ?? '');
      const customerId = String(ctx.state.servedCustomerId ?? '');
      const vendorName = String(ctx.state.servedVendorName ?? 'Tapri');
      ctx.executionCtx.waitUntil(
        Promise.all([
          broadcastToVendorBoard(ctx.env, vendorId, {
            type: 'ORDER_STATUS_CHANGED',
            orderId,
            tokenCode,
            status: 'SERVED',
            updatedAt: Number(ctx.state.servedAt ?? Date.now()),
          }),
          customerId
            ? sendFcmPushToUser(ctx.env, customerId, 'CUSTOMER', {
                title: `Order #${tokenCode} Served`,
                body: `Enjoy your order from ${vendorName}! Rate food & hygiene in Orders.`,
                channelId: 'chah_customer_updates',
                type: 'ORDER_STATUS',
                orderId,
                tokenCode,
                status: 'SERVED',
                vendorId,
              })
            : Promise.resolve(),
        ]),
      );
    },
  },

  // --- TRG_EOD_SETTLEMENT Handler ---
  EodExecuteSettlementBatch: {
    async execute(ctx) {
      const triggerMode = String(ctx.payload.triggerMode ?? 'MANUAL').toUpperCase() === 'CRON' ? 'CRON' : 'MANUAL';
      const triggeredBy = String(ctx.payload.triggeredBy ?? ctx.userName ?? 'OPS_ADMIN');
      const vendorIdFilter = ctx.payload.vendorId ? String(ctx.payload.vendorId).trim() : undefined;
      const summary = await runVendorEodSettlement(ctx.env, Date.now(), {
        triggerMode,
        triggeredBy,
        vendorIdFilter: vendorIdFilter || undefined,
        lockAlreadyHeld: true,
      });
      if (summary.status === 'LOCKED') {
        throw new AppHttpError(409, 'EOD_LOCK_BUSY', 'EOD Settlement Running', 'Another EOD settlement run is currently in progress.');
      }
      ctx.state.eodSummary = summary;
    },
  },
};

const QUEUEABLE_WHEN_PAUSED = new Set(['TRG_FRESH_BATCH_ALERT', 'TRG_EOD_SETTLEMENT']);
const CRITICAL_ON_FAILURE = new Set([
  'TRG_ORDER_CANCEL_REFUND',
  'TRG_EOD_SETTLEMENT',
  'TRG_CHAHPASS_ACTIVATE',
  'TRG_WALKIN_ORDER_PAY',
]);

function computeEntityLockKey(triggerCode: string, userId: string, payload: Record<string, unknown>): string | null {
  switch (triggerCode) {
    case 'TRG_CHAHPASS_ACTIVATE':
      return `wallet:${String(payload.targetUserId ?? userId)}`;
    case 'TRG_WALKIN_ORDER_PAY':
      return `wallet:${userId}`;
    case 'TRG_ORDER_CANCEL_REFUND':
    case 'TRG_ORDER_SERVED':
      return payload.orderId ? `order:${String(payload.orderId)}` : null;
    case 'TRG_EOD_SETTLEMENT':
      return payload.vendorId ? `eod:vendor:${String(payload.vendorId)}` : 'eod:global';
    case 'TRG_FRESH_BATCH_ALERT':
      return payload.vendorId ? `fresh_batch:${String(payload.vendorId)}` : null;
    default:
      return null;
  }
}

async function acquireEntityLock(env: Env, lockKey: string, execId: string, triggerCode: string): Promise<boolean> {
  const now = Date.now();
  const expiresAt = now + 25_000;
  for (let attempt = 0; attempt < 3; attempt++) {
    await env.DB.prepare(`DELETE FROM trigger_entity_locks WHERE lock_key = ? AND expires_at <= ?`)
      .bind(lockKey, now)
      .run()
      .catch(() => null);
    const res = await env.DB.prepare(
      `INSERT OR IGNORE INTO trigger_entity_locks (lock_key, exec_id, trigger_code, expires_at, created_at)
       VALUES (?, ?, ?, ?, ?)`,
    )
      .bind(lockKey, execId, triggerCode, expiresAt, now)
      .run()
      .catch(() => ({ meta: { changes: 1 } }));
    if (res.meta.changes && res.meta.changes > 0) return true;
    if (attempt < 2) {
      await new Promise((r) => setTimeout(r, 200));
    }
  }
  return false;
}

async function releaseEntityLock(env: Env, lockKey: string | null, execId: string): Promise<void> {
  if (!lockKey) return;
  await env.DB.prepare(`DELETE FROM trigger_entity_locks WHERE lock_key = ? AND exec_id = ?`)
    .bind(lockKey, execId)
    .run()
    .catch(() => null);
}

function classifySeverity(
  triggerCode: string,
  state: TriggerExecutionState,
  totalMs: number,
  failureError: unknown,
  ctxState: Record<string, unknown>,
): TriggerSeverity {
  if (triggerCode === 'TRG_EOD_SETTLEMENT') {
    if (state !== 'PROCESSED') return 'CRITICAL';
    const eod = ctxState.eodSummary as { status?: string; failedApiCount?: number } | undefined;
    if (!eod || eod.status === 'FAILED' || eod.status === 'PARTIAL' || eod.status === 'LOCKED' || (eod.failedApiCount ?? 0) > 0) {
      return 'CRITICAL';
    }
    return 'INFO';
  }
  if (state === 'FAILED' || state === 'ROLLED_BACK') {
    if (failureError instanceof AppHttpError && failureError.status >= 400 && failureError.status < 500) {
      if (triggerCode === 'TRG_ORDER_CANCEL_REFUND') {
        return 'CRITICAL';
      }
      return 'WARNING';
    }
    return CRITICAL_ON_FAILURE.has(triggerCode) ? 'CRITICAL' : 'WARNING';
  }
  if (state === 'WAITING' || state === 'TO_BE_PROCESSED') {
    return 'WARNING';
  }
  if (totalMs >= 1500) return 'WARNING';
  return 'INFO';
}

function mapLegacyStatus(state: TriggerExecutionState): string {
  switch (state) {
    case 'PROCESSED':
      return 'SUCCESS';
    case 'ROLLED_BACK':
      return 'ROLLED_BACK';
    case 'WAITING':
      return 'WAITING';
    case 'TO_BE_PROCESSED':
      return 'TO_BE_PROCESSED';
    case 'UNDER_PROCESSING':
      return 'UNDER_PROCESSING';
    default:
      return 'FAILED';
  }
}

export async function executeTriggerPipeline(ctx: PipelineContext): Promise<{
  execId: string;
  status: string;
  executionState: TriggerExecutionState;
  severity: TriggerSeverity;
  totalMs: number;
  traces: StepTrace[];
  result: Record<string, unknown>;
}> {
  const startedAt = Date.now();
  const retryCount = ctx.retryCount ?? 0;
  const maxRetries = ctx.maxRetries ?? 3;
  const def = await loadTriggerDefinition(ctx.env, ctx.triggerCode);
  if (!def) {
    throw new AppHttpError(404, 'TRIGGER_NOT_FOUND', 'Unknown Trigger', `Trigger ${ctx.triggerCode} does not exist.`);
  }

  const entityLockKey = computeEntityLockKey(ctx.triggerCode, ctx.userId, ctx.payload);

  // 1. Trigger PAUSED check (Ops Pause/Resume feature)
  if (!def.isActive) {
    const now = Date.now();
    const pausedSeverity: TriggerSeverity = ctx.triggerCode === 'TRG_EOD_SETTLEMENT' ? 'CRITICAL' : 'WARNING';
    if (QUEUEABLE_WHEN_PAUSED.has(ctx.triggerCode) || ctx.allowDeferredRetry) {
      await ctx.env.DB.prepare(
        `INSERT OR REPLACE INTO trigger_execution_logs
         (exec_id, idempotency_key, trigger_code, user_id, status, execution_state, severity,
          entity_lock_key, payload_json, retry_count, max_retries, next_retry_at, step_traces_json,
          total_ms, error_message, created_at, updated_at)
         VALUES (?, ?, ?, ?, 'TO_BE_PROCESSED', 'TO_BE_PROCESSED', ?, ?, ?, ?, ?, ?, '[]', ?, ?, ?, ?)`,
      )
        .bind(
          ctx.execId,
          ctx.idempotencyKey,
          ctx.triggerCode,
          ctx.userId,
          pausedSeverity,
          entityLockKey,
          JSON.stringify(ctx.payload),
          retryCount,
          maxRetries,
          now + 60_000,
          now - startedAt,
          `Trigger ${ctx.triggerCode} is PAUSED by Ops — queued as TO_BE_PROCESSED until resumed.`,
          startedAt,
          now,
        )
        .run();

      return {
        execId: ctx.execId,
        status: 'TO_BE_PROCESSED',
        executionState: 'TO_BE_PROCESSED',
        severity: pausedSeverity,
        totalMs: now - startedAt,
        traces: [],
        result: { queued: true, reason: 'Trigger paused by Ops; will auto-run on resume.' },
      };
    }

    ctx.executionCtx.waitUntil(
      ctx.env.DB.prepare(
        `INSERT OR REPLACE INTO trigger_execution_logs
         (exec_id, idempotency_key, trigger_code, user_id, status, execution_state, severity,
          entity_lock_key, payload_json, retry_count, max_retries, next_retry_at, step_traces_json,
          total_ms, error_message, created_at, updated_at)
         VALUES (?, ?, ?, ?, 'WAITING', 'WAITING', ?, ?, ?, ?, ?, ?, '[]', ?, ?, ?, ?)`,
      )
        .bind(
          ctx.execId,
          ctx.idempotencyKey,
          ctx.triggerCode,
          ctx.userId,
          pausedSeverity,
          entityLockKey,
          JSON.stringify(ctx.payload),
          retryCount,
          maxRetries,
          now + 60_000,
          now - startedAt,
          `Trigger ${ctx.triggerCode} is currently paused by Ops.`,
          startedAt,
          now,
        )
        .run(),
    );

    throw new AppHttpError(
      503,
      'TRIGGER_PAUSED',
      'Temporarily Paused',
      `${ctx.triggerCode} is paused by Operations during rush/maintenance. Please try again shortly.`,
    );
  }

  if (def.steps.length === 0) {
    throw new AppHttpError(404, 'TRIGGER_NO_STEPS', 'No Enabled Steps', `Trigger ${ctx.triggerCode} has no enabled steps.`);
  }

  // 2. Acquire entity-scoped conflict lock (prevents e.g. ChahPass vs Order collision on same user wallet)
  if (entityLockKey) {
    const acquired = await acquireEntityLock(ctx.env, entityLockKey, ctx.execId, ctx.triggerCode);
    if (!acquired) {
      const now = Date.now();
      const nextRetryAt = now + 30_000;
      const lockSeverity: TriggerSeverity = ctx.triggerCode === 'TRG_EOD_SETTLEMENT' ? 'CRITICAL' : 'WARNING';
      await ctx.env.DB.prepare(
        `INSERT OR REPLACE INTO trigger_execution_logs
         (exec_id, idempotency_key, trigger_code, user_id, status, execution_state, severity,
          entity_lock_key, payload_json, retry_count, max_retries, next_retry_at, step_traces_json,
          total_ms, error_message, created_at, updated_at)
         VALUES (?, ?, ?, ?, 'WAITING', 'WAITING', ?, ?, ?, ?, ?, ?, '[]', ?, ?, ?, ?)`,
      )
        .bind(
          ctx.execId,
          ctx.idempotencyKey,
          ctx.triggerCode,
          ctx.userId,
          lockSeverity,
          entityLockKey,
          JSON.stringify(ctx.payload),
          retryCount,
          maxRetries,
          nextRetryAt,
          now - startedAt,
          `Entity lock busy (${entityLockKey}) — parked in WAITING for automatic retry.`,
          startedAt,
          now,
        )
        .run();

      if (ctx.allowDeferredRetry) {
        return {
          execId: ctx.execId,
          status: 'WAITING',
          executionState: 'WAITING',
          severity: lockSeverity,
          totalMs: now - startedAt,
          traces: [],
          result: { queued: true, state: 'WAITING', nextRetryAt },
        };
      }
      throw new AppHttpError(
        409,
        'TRIGGER_CONFLICT_WAITING',
        'Processing Another Action',
        'Another update on your account is finishing. Your request is queued and will retry automatically.',
      );
    }
  }

  const traces: StepTrace[] = [];
  const completedRollbacks: Array<{ step: PipelineStepRow; handler: ServiceHandler }> = [];
  let executionState: TriggerExecutionState = 'UNDER_PROCESSING';
  let failureError: unknown = null;

  try {
    for (const step of def.steps) {
      const handler = SERVICE_HANDLERS[step.handler_key];
      if (!handler) {
        traces.push({
          serviceCode: step.service_code,
          handlerKey: step.handler_key,
          stepOrder: step.step_order,
          status: 'SKIPPED',
          durationMs: 0,
          attempts: 0,
          message: 'No registered handler',
        });
        continue;
      }

      const stepStart = Date.now();
      const stepConfig = JSON.parse(step.config_json || '{}') as Record<string, unknown>;
      let attempts = 0;
      let stepErr: unknown = null;

      while (attempts <= step.max_retries) {
        attempts++;
        try {
          await handler.execute(ctx, stepConfig);
          stepErr = null;
          break;
        } catch (err) {
          stepErr = err;
          if (err instanceof AppHttpError && err.status >= 400 && err.status < 500) {
            break;
          }
        }
      }

      if (stepErr === null) {
        traces.push({
          serviceCode: step.service_code,
          handlerKey: step.handler_key,
          stepOrder: step.step_order,
          status: 'SUCCESS',
          durationMs: Date.now() - stepStart,
          attempts,
        });
        if (step.supports_rollback === 1 && handler.compensate) {
          completedRollbacks.push({ step, handler });
        }
      } else {
        traces.push({
          serviceCode: step.service_code,
          handlerKey: step.handler_key,
          stepOrder: step.step_order,
          status: 'FAILED',
          durationMs: Date.now() - stepStart,
          attempts,
          message: stepErr instanceof Error ? stepErr.message : 'Step failed',
        });

        if (step.is_critical === 1) {
          failureError = stepErr;
          const isDeterministic4xx = stepErr instanceof AppHttpError && stepErr.status >= 400 && stepErr.status < 500;
          const canDeferToWaiting = !isDeterministic4xx && retryCount < maxRetries && completedRollbacks.length === 0;

          if (canDeferToWaiting) {
            executionState = 'WAITING';
          } else {
            // Transient error after max retries OR deterministic 4xx OR partial side-effects -> Saga Rollback
            executionState = completedRollbacks.length > 0 ? 'ROLLED_BACK' : 'FAILED';
            for (const entry of completedRollbacks.reverse()) {
              const rbStart = Date.now();
              try {
                await entry.handler.compensate?.(ctx);
                traces.push({
                  serviceCode: entry.step.service_code,
                  handlerKey: `${entry.step.handler_key}:compensate`,
                  stepOrder: entry.step.step_order,
                  status: 'ROLLED_BACK',
                  durationMs: Date.now() - rbStart,
                  attempts: 1,
                });
              } catch {
                // Best-effort rollback; 5-min Cron cleans any leftover stock_locks
              }
            }
          }
          break;
        }
      }
    }

    if (!failureError) {
      executionState = 'PROCESSED';
    }
  } finally {
    await releaseEntityLock(ctx.env, entityLockKey, ctx.execId);
  }

  const finishedAt = Date.now();
  const totalMs = finishedAt - startedAt;
  const severity = classifySeverity(ctx.triggerCode, executionState, totalMs, failureError, ctx.state);
  const legacyStatus = mapLegacyStatus(executionState);
  const errMsg = failureError instanceof Error ? failureError.message : null;
  const nextRetryAt = executionState === 'WAITING' ? finishedAt + 45_000 : null;

  // Storage optimization: omit payload_json on fast INFO successes; keep full replay payload on WARNING/CRITICAL/WAITING/FAILED/ROLLED_BACK
  const storedPayload = severity === 'INFO' && executionState === 'PROCESSED' ? null : JSON.stringify(ctx.payload);
  const storedTraces =
    severity === 'INFO' && executionState === 'PROCESSED'
      ? JSON.stringify(
          traces.map((t) => ({
            serviceCode: t.serviceCode,
            handlerKey: t.handlerKey,
            stepOrder: t.stepOrder,
            status: t.status,
            durationMs: t.durationMs,
            attempts: t.attempts,
          })),
        )
      : JSON.stringify(traces);

  const writePromise = ctx.env.DB.prepare(
    `INSERT OR REPLACE INTO trigger_execution_logs
     (exec_id, idempotency_key, trigger_code, user_id, status, execution_state, severity,
      entity_lock_key, payload_json, retry_count, max_retries, next_retry_at, step_traces_json,
      total_ms, error_message, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      ctx.execId,
      ctx.idempotencyKey,
      ctx.triggerCode,
      ctx.userId,
      legacyStatus,
      executionState,
      severity,
      entityLockKey,
      storedPayload,
      retryCount,
      maxRetries,
      nextRetryAt,
      storedTraces,
      totalMs,
      errMsg,
      startedAt,
      finishedAt,
    )
    .run();

  if (ctx.isManualReplay || executionState === 'WAITING') {
    await writePromise;
  } else {
    ctx.executionCtx.waitUntil(writePromise);
  }

  if (failureError) {
    throw failureError;
  }

  return {
    execId: ctx.execId,
    status: legacyStatus,
    executionState,
    severity,
    totalMs,
    traces,
    result: {
      orderId: ctx.state.orderId,
      tokenCode: ctx.state.tokenCode,
      pricing: ctx.state.pricing,
      refundId: ctx.state.refundId,
      refundedPaise: ctx.state.refundedPaise,
      chahPassExpiresAt: ctx.state.chahPassExpiresAt,
      bonusChahCoins: ctx.state.chahPassBonusCoins,
      alertId: ctx.state.alertId,
      alertMessage: ctx.state.alertMessage,
      eodSummary: ctx.state.eodSummary,
    },
  };
}

/**
 * Called by 5-min Cron: picks up WAITING / TO_BE_PROCESSED trigger executions whose retry timer is due.
 * Retries up to max_retries; if still failing on final attempt, executeTriggerPipeline rolls back & marks CRITICAL.
 */
export async function processPendingTriggerRetries(env: Env, now: number): Promise<number> {
  const pending = await env.DB.prepare(
    `SELECT exec_id, idempotency_key, trigger_code, user_id, payload_json, retry_count, max_retries
     FROM trigger_execution_logs
     WHERE execution_state IN ('WAITING', 'TO_BE_PROCESSED')
       AND (next_retry_at IS NULL OR next_retry_at <= ?)
     ORDER BY created_at ASC
     LIMIT 15`,
  )
    .bind(now)
    .all<{
      exec_id: string;
      idempotency_key: string;
      trigger_code: string;
      user_id: string;
      payload_json: string | null;
      retry_count: number;
      max_retries: number;
    }>();

  let processed = 0;
  const rules = await loadDynamicRules(env);

  for (const job of pending.results ?? []) {
    const def = await loadTriggerDefinition(env, job.trigger_code);
    if (!def || !def.isActive) continue; // Stay queued while trigger is still paused

    const user = await env.DB.prepare(`SELECT email, full_name, roles_json FROM users WHERE id = ? LIMIT 1`)
      .bind(job.user_id)
      .first<{ email: string; full_name: string; roles_json: string }>();

    const roles = user ? (JSON.parse(user.roles_json || '["CUSTOMER"]') as AppRole[]) : (['OPS_ADMIN'] as AppRole[]);
    const payload = job.payload_json ? (JSON.parse(job.payload_json) as Record<string, unknown>) : {};

    await env.DB.prepare(`UPDATE trigger_execution_logs SET execution_state = 'UNDER_PROCESSING', updated_at = ? WHERE exec_id = ?`)
      .bind(Date.now(), job.exec_id)
      .run();

    try {
      await executeTriggerPipeline({
        env,
        executionCtx: { waitUntil: () => undefined },
        execId: job.exec_id,
        triggerCode: job.trigger_code,
        idempotencyKey: job.idempotency_key,
        userId: job.user_id,
        userEmail: user?.email ?? 'system@chahsamosa.in',
        userName: user?.full_name ?? 'System Retry',
        roles,
        payload,
        rules,
        state: {},
        retryCount: Number(job.retry_count ?? 0) + 1,
        maxRetries: Number(job.max_retries ?? 3),
        allowDeferredRetry: true,
        isManualReplay: true,
      });
    } catch {
      // Final error state & rollback already persisted by executeTriggerPipeline
    }
    processed++;
  }
  return processed;
}

/**
 * Ops Manual Replay: re-runs a WAITING, TO_BE_PROCESSED, FAILED, or ROLLED_BACK trigger execution on demand.
 */
export async function replayTriggerExecution(
  env: Env,
  executionCtx: Pick<ExecutionContext, 'waitUntil'>,
  execId: string,
  adminRoles: AppRole[],
): Promise<{
  execId: string;
  status: string;
  executionState: TriggerExecutionState;
  severity: TriggerSeverity;
  totalMs: number;
  traces: StepTrace[];
  result: Record<string, unknown>;
}> {
  const row = await env.DB.prepare(
    `SELECT exec_id, idempotency_key, trigger_code, user_id, payload_json, execution_state, retry_count, max_retries
     FROM trigger_execution_logs WHERE exec_id = ? LIMIT 1`,
  )
    .bind(execId)
    .first<{
      exec_id: string;
      idempotency_key: string;
      trigger_code: string;
      user_id: string;
      payload_json: string | null;
      execution_state: string;
      retry_count: number;
      max_retries: number;
    }>();

  if (!row) {
    throw new AppHttpError(404, 'TRACE_NOT_FOUND', 'Trace Not Found', 'Execution trace does not exist.');
  }
  if (row.execution_state === 'PROCESSED') {
    throw new AppHttpError(409, 'ALREADY_PROCESSED', 'Already Processed', 'This trigger execution already completed successfully.');
  }

  const user = await env.DB.prepare(`SELECT email, full_name, roles_json FROM users WHERE id = ? LIMIT 1`)
    .bind(row.user_id)
    .first<{ email: string; full_name: string; roles_json: string }>();

  const payload = row.payload_json ? (JSON.parse(row.payload_json) as Record<string, unknown>) : {};
  const rules = await loadDynamicRules(env);

  return executeTriggerPipeline({
    env,
    executionCtx,
    execId: row.exec_id,
    triggerCode: row.trigger_code,
    idempotencyKey: row.idempotency_key,
    userId: row.user_id,
    userEmail: user?.email ?? 'ops@chahsamosa.in',
    userName: user?.full_name ?? 'Ops Replay',
    roles: Array.from(new Set([...(user ? (JSON.parse(user.roles_json || '["CUSTOMER"]') as AppRole[]) : []), ...adminRoles])),
    payload,
    rules,
    state: {},
    retryCount: Number(row.retry_count ?? 0) + 1,
    maxRetries: Math.max(Number(row.max_retries ?? 3), Number(row.retry_count ?? 0) + 1),
    allowDeferredRetry: false,
    isManualReplay: true,
  });
}
