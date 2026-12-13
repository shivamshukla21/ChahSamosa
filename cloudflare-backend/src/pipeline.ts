import { constantTimeEqual, getIstDateKey, getIstMonthKey, haversineMeters, hmacSha256Hex } from './crypto';
import { AppHttpError, type Env, type PipelineContext, type PipelineStepRow, type StepTrace } from './types';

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

export async function loadOrderedPipelineSteps(env: Env, triggerCode: string): Promise<PipelineStepRow[]> {
  const kvKey = `pipeline:${triggerCode}`;
  const cached = await env.CACHE_KV.get(kvKey, 'json');
  if (Array.isArray(cached)) {
    return cached as PipelineStepRow[];
  }
  const rows = await env.DB.prepare(
    `SELECT p.id, p.trigger_code, p.service_code, s.handler_key, p.step_order, p.is_enabled,
            p.config_json, s.timeout_ms, s.max_retries, s.is_critical, s.supports_rollback
     FROM trigger_service_pipeline p
     JOIN triggers_master t ON t.trigger_code = p.trigger_code
     JOIN services_registry s ON s.service_code = p.service_code
     WHERE p.trigger_code = ? AND t.is_active = 1 AND p.is_enabled = 1
     ORDER BY p.step_order ASC`,
  )
    .bind(triggerCode)
    .all<PipelineStepRow>();

  const steps = rows.results ?? [];
  await env.CACHE_KV.put(kvKey, JSON.stringify(steps), { expirationTtl: 300 });
  return steps;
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
          if (config.fallbackToPreorderIfDenied) {
            effectiveMode = 'PREORDER';
          } else {
            throw new AppHttpError(
              403,
              'OUTSIDE_TAPRI_RADIUS',
              'Move Closer to Counter',
              `Walk-in QR discount requires being within ${maxRadius}m of the tapri.`,
            );
          }
        }
      }
      ctx.state.effectiveOrderMode = effectiveMode;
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
          `SELECT id, name, price_paise, stock_qty FROM menu_items WHERE id = ? AND vendor_id = ? AND is_available = 1`,
        )
          .bind(item.menuItemId, vendorId)
          .first<{ id: string; name: string; price_paise: number; stock_qty: number }>();

        if (!menuRow) {
          throw new AppHttpError(404, 'ITEM_NOT_FOUND', 'Item Unavailable', 'One or more menu items are unavailable.');
        }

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

        const lockId = `lock_${crypto.randomUUID().slice(0, 12)}`;
        await ctx.env.DB.prepare(
          `INSERT INTO stock_locks (id, idempotency_key, menu_item_id, qty, status, expires_at, created_at)
           VALUES (?, ?, ?, ?, 'LOCKED', ?, ?)`,
        )
          .bind(lockId, ctx.idempotencyKey, menuRow.id, qty, expiresAt, now)
          .run();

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
        await ctx.env.DB.batch([
          ctx.env.DB.prepare(`UPDATE stock_locks SET status = 'RELEASED' WHERE id = ? AND status = 'LOCKED'`).bind(line.lockId),
          ctx.env.DB.prepare(`UPDATE menu_items SET stock_qty = stock_qty + ?, updated_at = ? WHERE id = ?`).bind(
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
      const paymentMethod = String(ctx.payload.paymentMethod ?? 'CHAH_WALLET');
      const customerVpa = String(ctx.payload.customerVpa ?? '').trim().toLowerCase();
      const todayIst = getIstDateKey();

      // Anti-fraud: block vendor self-orders & VPA collusion
      if (config.enforceSelfOrderBlock !== false) {
        const userRow = await ctx.env.DB.prepare(`SELECT phone_hash FROM users WHERE id = ?`)
          .bind(ctx.userId)
          .first<{ phone_hash: string }>();

        if (
          String(vendor.owner_user_id) === ctx.userId ||
          (userRow && userRow.phone_hash === String(vendor.owner_phone_hash)) ||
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

      // Max 2 discounted visits per user per vendor per day
      const maxVisits = Number(ctx.rules.max_discounted_visits_per_vendor_day ?? '2');
      const visitsRow = await ctx.env.DB.prepare(
        `SELECT COUNT(*) AS cnt FROM orders
         WHERE customer_id = ? AND vendor_id = ? AND settlement_date = ? AND instant_discount_paise > 0`,
      )
        .bind(ctx.userId, String(vendor.id), todayIst)
        .first<{ cnt: number }>();

      const discountEligible = (visitsRow?.cnt ?? 0) < maxVisits && String(vendor.bypass_flag_status) !== 'FLAGGED_BYPASS';
      const instantBps =
        paymentMethod === 'CHAH_WALLET'
          ? Number(ctx.rules.instant_cashback_wallet_bps ?? '300')
          : Number(ctx.rules.instant_cashback_razorpay_bps ?? '200');
      const instantDiscountPaise = discountEligible ? Math.round((grossPaise * instantBps) / 10_000) : 0;

      // Minimum ₹30 for ChahCoins & Leaderboard points
      const minPointsPaise = Number(ctx.rules.min_order_paise_for_points ?? '3000');
      const chahCoinsBps = Number(ctx.rules.chahcoins_reward_bps ?? '250');
      const chahCoinsEarned =
        grossPaise >= minPointsPaise ? Math.max(1, Math.round(((grossPaise * chahCoinsBps) / 10_000) / 100)) : 0;

      // Progressive daily vendor commission slab (8% -> 5% -> 2%, or 0% if Golden Kulhad reward active!)
      const now = Date.now();
      const currentDailyCount = String(vendor.daily_count_date) === todayIst ? Number(vendor.daily_order_count ?? 0) : 0;
      const nextOrderIndex = currentDailyCount + 1;
      let commissionSlabBps = 800;

      if (Number(vendor.zero_commission_until ?? 0) > now) {
        commissionSlabBps = 0;
      } else {
        const slabs = JSON.parse(ctx.rules.commission_slabs_json ?? '[{"maxOrders":30,"bps":800},{"maxOrders":75,"bps":500},{"maxOrders":99999,"bps":200}]') as CommissionSlab[];
        for (const slab of slabs) {
          if (nextOrderIndex <= slab.maxOrders) {
            commissionSlabBps = slab.bps;
            break;
          }
        }
      }

      const commissionPaise = Math.round((grossPaise * commissionSlabBps) / 10_000);
      const gstOnCommissionPaise = Math.round((commissionPaise * 18) / 100);
      const rewardPoolPaise = Math.round((grossPaise * Number(ctx.rules.reward_pool_bps ?? '100')) / 10_000);
      const payableByCustomerPaise = Math.max(0, grossPaise - instantDiscountPaise);
      const gatewayFeePaise = paymentMethod === 'RAZORPAY' ? Math.round((payableByCustomerPaise * 236) / 10_000) : 0;
      const vendorNetPayablePaise = Math.max(0, grossPaise - commissionPaise - gstOnCommissionPaise);
      const platformNetProfitPaise = commissionPaise - instantDiscountPaise - rewardPoolPaise - gatewayFeePaise;

      ctx.state.pricing = {
        grossPaise,
        instantDiscountPaise,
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

  // Step 4: Atomic ChahWallet paise debit OR Razorpay HMAC-SHA256 verification
  RazorpayOrWalletVerify: {
    async execute(ctx) {
      const paymentMethod = String(ctx.payload.paymentMethod ?? 'CHAH_WALLET');
      const pricing = ctx.state.pricing as Record<string, number>;
      const amountToChargePaise = pricing.payableByCustomerPaise;
      const now = Date.now();

      if (paymentMethod === 'CHAH_WALLET') {
        const res = await ctx.env.DB.prepare(
          `UPDATE wallets SET balance_paise = balance_paise - ?, updated_at = ?
           WHERE user_id = ? AND balance_paise >= ?`,
        )
          .bind(amountToChargePaise, now, ctx.userId, amountToChargePaise)
          .run();

        if (!res.meta.changes || res.meta.changes === 0) {
          throw new AppHttpError(
            402,
            'INSUFFICIENT_WALLET_BALANCE',
            'Insufficient ChahWallet Balance',
            `Need ₹${(amountToChargePaise / 100).toFixed(2)} in ChahWallet. Top up ₹300+ for ₹0-fee 1-second checkout.`,
          );
        }

        await ctx.env.DB.prepare(
          `INSERT INTO wallet_ledger_entries
           (id, user_id, idempotency_key, entry_type, delta_paise, delta_chahcoins, reference_id, description, created_at)
           VALUES (?, ?, ?, 'ORDER_DEBIT', ?, ?, ?, ?, ?)`,
        )
          .bind(
            `wle_${crypto.randomUUID().slice(0, 12)}`,
            ctx.userId,
            `debit_${ctx.idempotencyKey}`,
            -amountToChargePaise,
            pricing.chahCoinsEarned,
            ctx.idempotencyKey,
            'ChahSamosa Counter Order (3% Instant Saved)',
            now,
          )
          .run();

        ctx.state.walletDebitedPaise = amountToChargePaise;
        return;
      }

      if (paymentMethod === 'RAZORPAY') {
        const razorpayOrderId = String(ctx.payload.razorpayOrderId ?? '');
        const razorpayPaymentId = String(ctx.payload.razorpayPaymentId ?? '');
        const razorpaySignature = String(ctx.payload.razorpaySignature ?? '');

        if (!razorpayOrderId || !razorpayPaymentId || !razorpaySignature) {
          throw new AppHttpError(400, 'MISSING_RAZORPAY_PROOF', 'Payment Verification Required', 'Razorpay order, payment ID, and signature are required.');
        }
        const secret = ctx.env.RAZORPAY_KEY_SECRET;
        if (!secret) {
          throw new AppHttpError(500, 'RAZORPAY_NOT_CONFIGURED', 'Payment Gateway Unconfigured', 'Configure RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.');
        }

        const expected = await hmacSha256Hex(secret, `${razorpayOrderId}|${razorpayPaymentId}`);
        if (!constantTimeEqual(expected, razorpaySignature)) {
          throw new AppHttpError(400, 'INVALID_RAZORPAY_SIGNATURE', 'Payment Verification Failed', 'HMAC-SHA256 payment signature mismatch.');
        }
        ctx.state.razorpayOrderId = razorpayOrderId;
        ctx.state.razorpayPaymentId = razorpayPaymentId;
        return;
      }

      throw new AppHttpError(400, 'UNSUPPORTED_PAYMENT_METHOD', 'Unsupported Payment Method', `Payment method ${paymentMethod} is not supported.`);
    },
    async compensate(ctx) {
      const debited = Number(ctx.state.walletDebitedPaise ?? 0);
      if (debited > 0) {
        const now = Date.now();
        await ctx.env.DB.batch([
          ctx.env.DB.prepare(`UPDATE wallets SET balance_paise = balance_paise + ?, updated_at = ? WHERE user_id = ?`).bind(
            debited,
            now,
            ctx.userId,
          ),
          ctx.env.DB.prepare(
            `INSERT OR IGNORE INTO wallet_ledger_entries
             (id, user_id, idempotency_key, entry_type, delta_paise, delta_chahcoins, reference_id, description, created_at)
             VALUES (?, ?, ?, 'REFUND', ?, 0, ?, 'Automatic Saga Rollback Refund', ?)`,
          ).bind(`wle_${crypto.randomUUID().slice(0, 12)}`, ctx.userId, `refund_${ctx.idempotencyKey}`, debited, ctx.idempotencyKey, now),
        ]);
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

      const prefixPool = String(config.prefixPool ?? 'ABCDEFGHJKLMNPQRSTUVWXYZ');
      const letter = prefixPool[Math.floor(Math.random() * prefixPool.length)];
      const num = String((Number(pricing.nextDailyCount) % 90) + 10);
      const tokenCode = `${letter}${num}`;
      const orderId = `ord_${crypto.randomUUID().slice(0, 12)}`;
      const now = Date.now();

      const statements: D1PreparedStatement[] = [
        ctx.env.DB.prepare(
          `INSERT INTO orders
           (id, idempotency_key, customer_id, vendor_id, zone_id, order_mode, token_code, status,
            payment_method, payment_status, razorpay_order_id, razorpay_payment_id, customer_vpa,
            gross_paise, instant_discount_paise, chahcoins_earned, commission_slab_bps,
            commission_paise, gst_on_commission_paise, reward_pool_paise, gateway_fee_paise,
            vendor_net_payable_paise, platform_net_profit_paise, settlement_date, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, 'NEW', ?, 'PAID', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        ).bind(
          orderId,
          ctx.idempotencyKey,
          ctx.userId,
          String(vendor.id),
          String(vendor.zone_id),
          String(ctx.state.effectiveOrderMode ?? 'PREORDER'),
          tokenCode,
          String(ctx.payload.paymentMethod ?? 'CHAH_WALLET'),
          (ctx.state.razorpayOrderId as string | undefined) ?? null,
          (ctx.state.razorpayPaymentId as string | undefined) ?? null,
          String(ctx.payload.customerVpa ?? '') || null,
          Number(pricing.grossPaise),
          Number(pricing.instantDiscountPaise),
          Number(pricing.chahCoinsEarned),
          Number(pricing.commissionSlabBps),
          Number(pricing.commissionPaise),
          Number(pricing.gstOnCommissionPaise),
          Number(pricing.rewardPoolPaise),
          Number(pricing.gatewayFeePaise),
          Number(pricing.vendorNetPayablePaise),
          Number(pricing.platformNetProfitPaise),
          String(pricing.settlementDate),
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

  // Step 6: Leaderboard & Free Cup Progress
  LeaderboardAndCupCredit: {
    async execute(ctx, config) {
      const vendor = ctx.state.vendor as Record<string, unknown>;
      const pricing = ctx.state.pricing as Record<string, number>;
      const monthKey = getIstMonthKey();
      const pointsPer10Inr = Number(config.pointsPer10Inr ?? 5);
      const pointsEarned = pricing.chahCoinsEarned > 0 ? Math.max(5, Math.floor(pricing.grossPaise / 1000) * pointsPer10Inr) : 0;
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
        ).bind(monthKey, String(vendor.zone_id), ctx.userId, ctx.userName, pointsEarned),
        ctx.env.DB.prepare(
          `INSERT INTO monthly_vendor_scores (month_key, zone_id, vendor_id, vendor_name, verified_orders, hygiene_score, freshness_sla_pct, score)
           VALUES (?, ?, ?, ?, 1, ?, 98, 120)
           ON CONFLICT (month_key, zone_id, vendor_id) DO UPDATE SET
             verified_orders = verified_orders + 1,
             score = score + 100`,
        ).bind(monthKey, String(vendor.zone_id), String(vendor.id), String(vendor.name), Number(vendor.hygiene_score ?? 92)),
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

      // Non-blocking WebSocket push + KV menu stock invalidation + HTML receipt email
      ctx.executionCtx.waitUntil(
        (async () => {
          await ctx.env.CACHE_KV.delete(`menu:${String(vendor.id)}`);
          await broadcastToVendorBoard(ctx.env, String(vendor.id), {
            type: 'NEW_ORDER_TOKEN',
            orderId,
            tokenCode,
            status: 'NEW',
            customerName: ctx.userName.split(' ')[0] || 'Customer',
            grossPaise: Number(pricing.grossPaise),
            createdAt: now,
          });

          if (config.sendEmail && ctx.env.RESEND_API_KEY && ctx.env.RESEND_FROM_EMAIL) {
            const resp = await fetch('https://api.resend.com/emails', {
              method: 'POST',
              headers: {
                Authorization: `Bearer ${ctx.env.RESEND_API_KEY}`,
                'Content-Type': 'application/json',
              },
              body: JSON.stringify({
                from: ctx.env.RESEND_FROM_EMAIL,
                to: [ctx.userEmail],
                subject: `ChahSamosa Pickup Token #${tokenCode} — ${String(vendor.name)}`,
                html: `<h2>Token #${tokenCode} Confirmed!</h2>
                       <p>Show this token at <strong>${String(vendor.name)}</strong> counter.</p>
                       <p>Subtotal: ₹${(Number(pricing.grossPaise) / 100).toFixed(2)}<br/>
                          Instant Discount: -₹${(Number(pricing.instantDiscountPaise) / 100).toFixed(2)}<br/>
                          <strong>Paid: ₹${(Number(pricing.payableByCustomerPaise) / 100).toFixed(2)}</strong><br/>
                          ChahCoins Earned: +${Number(pricing.chahCoinsEarned)}</p>`,
              }),
            }).catch(() => null);
            if (resp?.ok) {
              await ctx.env.DB.prepare(`UPDATE orders SET receipt_emailed = 1 WHERE id = ?`).bind(orderId).run();
            }
          }
        })(),
      );
    },
  },

  // ChahWallet Top-up + Vendor ₹20 Onboarding Bonus (FAIL-CLOSED: requires verified Razorpay payment)
  WalletTopupCredit: {
    async execute(ctx, config) {
      const amountPaise = Math.floor(Number(ctx.payload.amountPaise ?? 0));
      const minTopup = Number(config.minTopupPaise ?? 10000);
      if (amountPaise < minTopup || amountPaise > 500_000) {
        throw new AppHttpError(400, 'INVALID_TOPUP_AMOUNT', 'Invalid Top-Up Amount', 'Top-up must be between ₹100 and ₹5,000.');
      }

      // Fail-closed: NEVER credit wallet without configured Razorpay secrets & verified HMAC-SHA256 payment proof
      if (!ctx.env.RAZORPAY_KEY_ID || !ctx.env.RAZORPAY_KEY_SECRET) {
        throw new AppHttpError(
          503,
          'RAZORPAY_UNCONFIGURED',
          'Payment Gateway Not Configured',
          'Wallet top-ups require live Razorpay verification. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.',
        );
      }

      const rzpOrderId = String(ctx.payload.razorpayOrderId ?? '').trim();
      const rzpPaymentId = String(ctx.payload.razorpayPaymentId ?? '').trim();
      const rzpSignature = String(ctx.payload.razorpaySignature ?? '').trim();
      if (!rzpOrderId || !rzpPaymentId || !rzpSignature) {
        throw new AppHttpError(
          400,
          'MISSING_RAZORPAY_PROOF',
          'Payment Verification Required',
          'Complete UPI/Card payment via Razorpay Checkout first. Missing order ID, payment ID, or signature.',
        );
      }

      const expected = await hmacSha256Hex(ctx.env.RAZORPAY_KEY_SECRET, `${rzpOrderId}|${rzpPaymentId}`);
      if (!constantTimeEqual(expected, rzpSignature)) {
        throw new AppHttpError(400, 'INVALID_RAZORPAY_SIGNATURE', 'Top-Up Verification Failed', 'Invalid Razorpay HMAC-SHA256 signature.');
      }

      // Prevent payment replay: verify this razorpayPaymentId has never been credited before
      const alreadyCredited = await ctx.env.DB.prepare(
        `SELECT id FROM wallet_ledger_entries WHERE idempotency_key = ? LIMIT 1`,
      )
        .bind(`topup_rzp_${rzpPaymentId}`)
        .first<{ id: string }>();
      if (alreadyCredited) {
        throw new AppHttpError(409, 'DUPLICATE_PAYMENT_PROOF', 'Payment Already Credited', 'This Razorpay payment has already been credited to ChahWallet.');
      }

      const now = Date.now();
      await ctx.env.DB.batch([
        ctx.env.DB.prepare(
          `INSERT INTO wallets (user_id, balance_paise, chahcoins_balance, streak_count, updated_at)
           VALUES (?, ?, 0, 0, ?)
           ON CONFLICT (user_id) DO UPDATE SET balance_paise = balance_paise + excluded.balance_paise, updated_at = excluded.updated_at`,
        ).bind(ctx.userId, amountPaise, now),
        ctx.env.DB.prepare(
          `INSERT INTO wallet_ledger_entries
           (id, user_id, idempotency_key, entry_type, delta_paise, delta_chahcoins, reference_id, description, created_at)
           VALUES (?, ?, ?, 'TOPUP', ?, 0, ?, 'ChahWallet Verified UPI Top-Up', ?)`,
        ).bind(`wle_${crypto.randomUUID().slice(0, 12)}`, ctx.userId, `topup_rzp_${rzpPaymentId}`, amountPaise, rzpPaymentId, now),
      ]);
      ctx.state.topupAmountPaise = amountPaise;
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
      const itemName = String(ctx.payload.itemName ?? 'Hot Aloo Samosa').slice(0, 60);
      const batchQty = Math.max(1, Math.min(200, Math.floor(Number(ctx.payload.batchQty ?? 20))));
      const vendor = await ctx.env.DB.prepare(`SELECT id, zone_id, name FROM vendors WHERE id = ? AND owner_user_id = ?`)
        .bind(vendorId, ctx.userId)
        .first<{ id: string; zone_id: string; name: string }>();
      if (!vendor) {
        throw new AppHttpError(403, 'VENDOR_OWNERSHIP_REQUIRED', 'Forbidden', 'Only the verified tapri owner can broadcast a Fresh Batch.');
      }

      const now = Date.now();
      const ttlMin = Number(config.ttlMinutes ?? 20);
      const alertId = `fb_${crypto.randomUUID().slice(0, 12)}`;
      const message = `${vendor.name}: ${batchQty} piping hot ${itemName} just out of the kadhai!`;

      await ctx.env.DB.prepare(
        `INSERT INTO fresh_batch_alerts (id, vendor_id, zone_id, item_name, batch_qty, message, created_at, expires_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      )
        .bind(alertId, vendor.id, vendor.zone_id, itemName, batchQty, message, now, now + ttlMin * 60_000)
        .run();

      ctx.executionCtx.waitUntil(
        (async () => {
          await ctx.env.CACHE_KV.delete(`vendors:${vendor.zone_id}`);
          await broadcastToVendorBoard(ctx.env, vendor.id, {
            type: 'FRESH_BATCH_ALERT',
            alertId,
            vendorId: vendor.id,
            vendorName: vendor.name,
            itemName,
            batchQty,
            message,
            createdAt: now,
          });
        })(),
      );

      ctx.state.alertId = alertId;
      ctx.state.alertMessage = message;
    },
  },
};

export async function executeTriggerPipeline(ctx: PipelineContext): Promise<{
  execId: string;
  status: string;
  totalMs: number;
  traces: StepTrace[];
  result: Record<string, unknown>;
}> {
  const startedAt = Date.now();
  const steps = await loadOrderedPipelineSteps(ctx.env, ctx.triggerCode);
  if (steps.length === 0) {
    throw new AppHttpError(404, 'TRIGGER_NOT_FOUND', 'Unknown Trigger', `Trigger ${ctx.triggerCode} is inactive or has no enabled steps.`);
  }

  const traces: StepTrace[] = [];
  const completedRollbacks: Array<{ step: PipelineStepRow; handler: ServiceHandler }> = [];
  let finalStatus: 'SUCCESS' | 'ROLLED_BACK' | 'FAILED' = 'SUCCESS';
  let failureError: unknown = null;

  for (const step of steps) {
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
        // Never retry deterministic 4xx business/fraud errors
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
        finalStatus = completedRollbacks.length > 0 ? 'ROLLED_BACK' : 'FAILED';
        // Execute Saga rollback in reverse order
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
            // Log best-effort rollback failure; 5-min Cron cleans any leftover stock_locks
          }
        }
        break;
      }
    }
  }

  const totalMs = Date.now() - startedAt;
  const errMsg = failureError instanceof Error ? failureError.message : null;

  // Non-blocking consolidated audit log write via ctx.waitUntil()
  ctx.executionCtx.waitUntil(
    ctx.env.DB.prepare(
      `INSERT INTO trigger_execution_logs
       (exec_id, idempotency_key, trigger_code, user_id, status, step_traces_json, total_ms, error_message, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    )
      .bind(
        ctx.execId,
        ctx.idempotencyKey,
        ctx.triggerCode,
        ctx.userId,
        finalStatus,
        JSON.stringify(traces),
        totalMs,
        errMsg,
        Date.now(),
      )
      .run(),
  );

  if (failureError) {
    throw failureError;
  }

  return {
    execId: ctx.execId,
    status: finalStatus,
    totalMs,
    traces,
    result: {
      orderId: ctx.state.orderId,
      tokenCode: ctx.state.tokenCode,
      pricing: ctx.state.pricing,
      topupAmountPaise: ctx.state.topupAmountPaise,
      vendorReferralBonusAwardedPaise: ctx.state.vendorReferralBonusAwardedPaise,
      alertId: ctx.state.alertId,
      alertMessage: ctx.state.alertMessage,
    },
  };
}
