import { getIstDateKey, getIstMonthKey } from './crypto';
import { AppHttpError, type AppRole, type Env } from './types';

const CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

function generateRoleReferralCode(role: string): string {
  const prefix = role === 'VENDOR' ? 'RFVND' : 'RFUSR';
  const bytes = new Uint8Array(5);
  crypto.getRandomValues(bytes);
  let suffix = '';
  for (let i = 0; i < bytes.length; i++) {
    suffix += CODE_ALPHABET[bytes[i] % CODE_ALPHABET.length];
  }
  return `${prefix}${suffix}`;
}

/**
 * Ensures every user/vendor has a unique role-scoped referral code
 * (RFVNDxxxxx for Vendors, RFUSRxxxxx for Customers), valid for 1 year (365 days)
 * from account creation for unlimited referrals.
 */
export async function ensureUserReferralCode(
  env: Env,
  userId: string,
  primaryRole: AppRole | string,
): Promise<string> {
  const normalizedRole = String(primaryRole || 'CUSTOMER').toUpperCase() === 'VENDOR' ? 'VENDOR' : 'CUSTOMER';
  const kvKey = `refcode:${userId}:${normalizedRole}`;
  const cachedCode = await env.CACHE_KV.get(kvKey).catch(() => null);
  if (cachedCode) {
    return cachedCode;
  }

  const row = await env.DB.prepare(`SELECT referral_code, primary_role FROM users WHERE id = ? LIMIT 1`)
    .bind(userId)
    .first<{ referral_code: string | null; primary_role: string }>();

  const effectiveRole = String(row?.primary_role || normalizedRole).toUpperCase();
  const expectedPrefix = effectiveRole === 'VENDOR' ? 'RFVND' : 'RFUSR';
  if (row?.referral_code && row.referral_code.startsWith(expectedPrefix)) {
    await env.CACHE_KV.put(kvKey, row.referral_code, { expirationTtl: 86400 }).catch(() => null);
    return row.referral_code;
  }

  for (let attempt = 0; attempt < 6; attempt++) {
    const candidate = generateRoleReferralCode(effectiveRole);
    try {
      await env.DB.prepare(`UPDATE users SET referral_code = ?, updated_at = ? WHERE id = ?`)
        .bind(candidate, Date.now(), userId)
        .run();
      await env.CACHE_KV.put(kvKey, candidate, { expirationTtl: 86400 }).catch(() => null);
      return candidate;
    } catch {
      // Unique collision retry
    }
  }
  const fallback = `${expectedPrefix}${userId.replace(/[^A-Za-z0-9]/g, '').slice(-5).toUpperCase()}`;
  await env.DB.prepare(`UPDATE users SET referral_code = ?, updated_at = ? WHERE id = ?`)
    .bind(fallback, Date.now(), userId)
    .run()
    .catch(() => null);
  await env.CACHE_KV.put(kvKey, fallback, { expirationTtl: 86400 }).catch(() => null);
  return fallback;
}

/**
 * Applies a referral code for a newly registered user.
 * Strict anti-abuse rules:
 *  - Can be applied AT MOST ONCE in a user's lifetime (referred_by_user_id IS NULL & referral_reward_settled = 0)
 *  - Must be within 30 days of account creation
 *  - Must be before the user has any completed/paid order
 *  - Blocks self-referral, same phone, or same email
 */
export async function applyReferralCodeForUser(
  env: Env,
  userId: string,
  rawCode: string,
  rules: Record<string, string>,
): Promise<{
  appliedCode: string;
  referrerName: string;
  referrerRole: string;
  minOrderPaise: number;
  expiresAt: number;
}> {
  const code = rawCode.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (!/^RF(VND|USR)[A-Z0-9]{4,8}$/.test(code)) {
    throw new AppHttpError(
      400,
      'INVALID_REFERRAL_CODE',
      'Invalid Referral Code',
      'Enter a valid ChahSamosa code starting with RFVND (Vendor) or RFUSR (Customer).',
    );
  }

  const windowDays = Math.max(1, Number(rules.referral_window_days ?? '30'));
  const codeValidityDays = Math.max(30, Number(rules.referral_code_validity_days ?? '365'));
  const minOrderPaise = Math.max(1000, Number(rules.referral_min_order_paise ?? '10000'));
  const now = Date.now();

  const [me, referrer, existingOrder] = await Promise.all([
    env.DB.prepare(
      `SELECT id, email, phone, created_at, referred_by_user_id, referred_by_code, referral_reward_settled
       FROM users WHERE id = ? LIMIT 1`,
    )
      .bind(userId)
      .first<{
        id: string;
        email: string | null;
        phone: string | null;
        created_at: number;
        referred_by_user_id: string | null;
        referred_by_code: string | null;
        referral_reward_settled: number;
      }>(),
    env.DB.prepare(
      `SELECT id, full_name, primary_role, email, phone, referral_code, created_at
       FROM users WHERE referral_code = ? LIMIT 1`,
    )
      .bind(code)
      .first<{
        id: string;
        full_name: string;
        primary_role: string;
        email: string | null;
        phone: string | null;
        referral_code: string;
        created_at: number;
      }>(),
    env.DB.prepare(`SELECT id FROM orders WHERE customer_id = ? AND status != 'CANCELLED' LIMIT 1`)
      .bind(userId)
      .first<{ id: string }>(),
  ]);

  if (!me) {
    throw new AppHttpError(404, 'USER_NOT_FOUND', 'Account Not Found', 'Please sign in again.');
  }
  if (me.referred_by_user_id || Number(me.referral_reward_settled ?? 0) !== 0) {
    throw new AppHttpError(
      409,
      'REFERRAL_ALREADY_USED',
      'Referral Already Applied',
      me.referred_by_code
        ? `Referral code ${me.referred_by_code} is already linked to your account. Referral codes can only be applied once.`
        : 'A referral benefit has already been used on this account.',
    );
  }
  const expiresAt = Number(me.created_at) + windowDays * 24 * 60 * 60 * 1000;
  if (now > expiresAt) {
    throw new AppHttpError(
      409,
      'REFERRAL_WINDOW_EXPIRED',
      '30-Day Referral Window Closed',
      `Referral codes can only be applied within ${windowDays} days of creating your ChahSamosa account.`,
    );
  }
  if (existingOrder) {
    throw new AppHttpError(
      409,
      'FIRST_ORDER_ALREADY_PLACED',
      'New Accounts Only',
      'Referral codes can only be applied before your first order.',
    );
  }
  if (!referrer) {
    throw new AppHttpError(404, 'REFERRAL_CODE_NOT_FOUND', 'Code Not Found', `No ChahSamosa vendor or member found with code ${code}.`);
  }
  const referrerCodeExpiresAt = Number(referrer.created_at ?? now) + codeValidityDays * 24 * 60 * 60 * 1000;
  if (now > referrerCodeExpiresAt) {
    throw new AppHttpError(
      409,
      'REFERRAL_CODE_EXPIRED',
      'Referral Code Expired',
      `This referral code exceeded its ${codeValidityDays}-day (1 year) validity period.`,
    );
  }
  if (
    referrer.id === me.id ||
    (me.phone && referrer.phone && me.phone === referrer.phone) ||
    (me.email && referrer.email && me.email.toLowerCase() === referrer.email.toLowerCase())
  ) {
    throw new AppHttpError(400, 'SELF_REFERRAL_BLOCKED', 'Self-Referral Not Allowed', 'You cannot apply your own referral code.');
  }

  const referrerRole = referrer.primary_role === 'VENDOR' ? 'VENDOR' : 'CUSTOMER';
  const updateRes = await env.DB.prepare(
    `UPDATE users
     SET referred_by_user_id = ?, referred_by_code = ?, referred_by_role = ?, referred_at = ?, updated_at = ?
     WHERE id = ? AND referred_by_user_id IS NULL AND referral_reward_settled = 0`,
  )
    .bind(referrer.id, referrer.referral_code, referrerRole, now, now, userId)
    .run();

  if (!updateRes.meta.changes || updateRes.meta.changes === 0) {
    throw new AppHttpError(409, 'REFERRAL_ALREADY_USED', 'Referral Already Applied', 'Referral code was already linked.');
  }

  return {
    appliedCode: referrer.referral_code,
    referrerName: referrer.full_name,
    referrerRole,
    minOrderPaise,
    expiresAt,
  };
}

/**
 * Runs inside TRG_ORDER_SERVED after an order transitions to SERVED:
 * 1) Updates monthly vendor Kulhad Cup progress (500 SERVED orders + >= 100 SERVED orders >= ₹100)
 *    and auto-credits +500 Free Branded Kulhad Cups once per calendar month.
 * 2) Settles one-time referral rewards (RFVND: 0% commission + 5% cashback up to ₹25 at referring vendor's tapri;
 *    RFUSR: 5% ChahCoins up to 20 coins) for referred users completing their first >= ₹100 SERVED order within 30 days.
 */
export async function processServedOrderMilestonesAndReferrals(
  env: Env,
  orderId: string,
  rules: Record<string, string>,
): Promise<{
  kulhadMilestoneUnlocked: boolean;
  referralRewardSettled: boolean;
  referralSummary?: string;
}> {
  const order = await env.DB.prepare(
    `SELECT o.id, o.customer_id, o.vendor_id, o.zone_id, o.gross_paise, o.commission_paise,
            o.gst_on_commission_paise, o.settlement_date, o.status,
            v.owner_user_id AS vendor_owner_user_id, v.name AS vendor_name, v.hygiene_score
     FROM orders o
     JOIN vendors v ON v.id = o.vendor_id
     WHERE o.id = ? LIMIT 1`,
  )
    .bind(orderId)
    .first<{
      id: string;
      customer_id: string;
      vendor_id: string;
      zone_id: string;
      gross_paise: number;
      commission_paise: number;
      gst_on_commission_paise: number;
      settlement_date: string;
      status: string;
      vendor_owner_user_id: string;
      vendor_name: string;
      hygiene_score: number;
    }>();

  if (!order || order.status !== 'SERVED') {
    return { kulhadMilestoneUnlocked: false, referralRewardSettled: false };
  }

  const now = Date.now();
  const monthKey = String(order.settlement_date || '').slice(0, 7) || getIstMonthKey(now);
  const monthStartPrefix = `${monthKey}-%`;
  const ordersTarget = Math.max(1, Number(rules.kulhad_monthly_orders_target ?? '500'));
  const highValueTarget = Math.max(1, Number(rules.kulhad_monthly_high_value_orders_target ?? '100'));
  const highValueMinPaise = Math.max(1000, Number(rules.kulhad_high_value_min_paise ?? '10000'));

  // 1. Kulhad Branded Cups Milestone Check (uses covering index idx_orders_vendor_status_date_gross)
  let kulhadMilestoneUnlocked = false;
  const [monthlyCounts, existingScore] = await Promise.all([
    env.DB.prepare(
      `SELECT COUNT(*) AS served_orders,
              SUM(CASE WHEN gross_paise >= ? THEN 1 ELSE 0 END) AS high_value_orders
       FROM orders
       WHERE vendor_id = ? AND status = 'SERVED' AND settlement_date LIKE ?`,
    )
      .bind(highValueMinPaise, order.vendor_id, monthStartPrefix)
      .first<{ served_orders: number; high_value_orders: number | null }>(),
    env.DB.prepare(
      `SELECT cup_milestone_awarded FROM monthly_vendor_scores WHERE month_key = ? AND vendor_id = ? LIMIT 1`,
    )
      .bind(monthKey, order.vendor_id)
      .first<{ cup_milestone_awarded: number }>(),
  ]);

  const servedCount = Number(monthlyCounts?.served_orders ?? 0);
  const highValueCount = Number(monthlyCounts?.high_value_orders ?? 0);
  const alreadyAwarded = Number(existingScore?.cup_milestone_awarded ?? 0) === 1;

  if (existingScore) {
    await env.DB.prepare(
      `UPDATE monthly_vendor_scores SET high_value_orders = ? WHERE month_key = ? AND vendor_id = ?`,
    )
      .bind(highValueCount, monthKey, order.vendor_id)
      .run()
      .catch(() => null);
  } else {
    await env.DB.prepare(
      `INSERT OR IGNORE INTO monthly_vendor_scores
       (month_key, zone_id, vendor_id, vendor_name, verified_orders, hygiene_score, freshness_sla_pct, score, high_value_orders, cup_milestone_awarded)
       VALUES (?, ?, ?, ?, ?, ?, 98, ?, ?, 0)`,
    )
      .bind(
        monthKey,
        order.zone_id,
        order.vendor_id,
        order.vendor_name,
        servedCount,
        Number(order.hygiene_score ?? 92),
        servedCount * 18,
        highValueCount,
      )
      .run()
      .catch(() => null);
  }

  if (!alreadyAwarded && servedCount >= ordersTarget && highValueCount >= highValueTarget) {
    const awardRes = await env.DB.prepare(
      `UPDATE monthly_vendor_scores SET cup_milestone_awarded = 1
       WHERE month_key = ? AND vendor_id = ? AND cup_milestone_awarded = 0`,
    )
      .bind(monthKey, order.vendor_id)
      .run();
    if (awardRes.meta.changes && awardRes.meta.changes > 0) {
      await env.DB.prepare(
        `UPDATE vendors SET free_cup_credits = free_cup_credits + 500 WHERE id = ?`,
      )
        .bind(order.vendor_id)
        .run();
      kulhadMilestoneUnlocked = true;
    }
  }

  // 2. Role-Based Referral Settlement (strictly on SERVED, strictly once per referred user ever)
  let referralRewardSettled = false;
  let referralSummary: string | undefined;

  const customer = await env.DB.prepare(
    `SELECT id, created_at, referred_by_user_id, referred_by_code, referred_by_role, referral_reward_settled
     FROM users WHERE id = ? LIMIT 1`,
  )
    .bind(order.customer_id)
    .first<{
      id: string;
      created_at: number;
      referred_by_user_id: string | null;
      referred_by_code: string | null;
      referred_by_role: string | null;
      referral_reward_settled: number;
    }>();

  if (customer?.referred_by_user_id && Number(customer.referral_reward_settled ?? 0) === 0) {
    const windowDays = Math.max(1, Number(rules.referral_window_days ?? '30'));
    const minOrderPaise = Math.max(1000, Number(rules.referral_min_order_paise ?? '10000'));
    const windowDeadline = Number(customer.created_at) + windowDays * 24 * 60 * 60 * 1000;

    if (now > windowDeadline) {
      // Permanently close expired referee eligibility so they cannot re-apply another code after 30 days
      await env.DB.prepare(`UPDATE users SET referral_reward_settled = 2, updated_at = ? WHERE id = ? AND referral_reward_settled = 0`)
        .bind(now, customer.id)
        .run()
        .catch(() => null);
      return { kulhadMilestoneUnlocked, referralRewardSettled: false };
    }

    if (Number(order.gross_paise) >= minOrderPaise) {
      const refRole = String(customer.referred_by_role ?? '').toUpperCase();
      const refCode = String(customer.referred_by_code ?? '');

      if (refRole === 'VENDOR') {
        // Vendor referral benefit applies when the referred user completes their first >= ₹100 SERVED order at the referring vendor's tapri
        if (order.vendor_owner_user_id === customer.referred_by_user_id) {
          const cashbackBps = Math.max(0, Math.min(1000, Number(rules.vendor_referral_cashback_bps ?? '500')));
          const maxCashbackPaise = Math.max(0, Number(rules.vendor_referral_max_cashback_paise ?? '2500'));
          const cashbackPaise = Math.min(maxCashbackPaise, Math.round((Number(order.gross_paise) * cashbackBps) / 10_000));
          const commissionRebate = Number(order.commission_paise ?? 0);
          const gstRebate = Number(order.gst_on_commission_paise ?? 0);
          const totalVendorDelta = commissionRebate + gstRebate + cashbackPaise;
          const rewardId = `refr_${crypto.randomUUID().slice(0, 12)}`;
          const todayIst = getIstDateKey(now);

          const lockUser = await env.DB.prepare(
            `UPDATE users SET referral_reward_settled = 1, updated_at = ? WHERE id = ? AND referral_reward_settled = 0`,
          )
            .bind(now, customer.id)
            .run();

          if (lockUser.meta.changes && lockUser.meta.changes > 0) {
            const vendorReferralCostPaise = commissionRebate + cashbackPaise;
            await env.DB.batch([
              env.DB.prepare(
                `INSERT INTO referral_rewards
                 (id, referrer_user_id, referrer_role, referrer_vendor_id, referee_user_id, referral_code, order_id, order_gross_paise, commission_rebated_paise, gst_rebated_paise, cashback_paise, coins_awarded, status, created_at)
                 VALUES (?, ?, 'VENDOR', ?, ?, ?, ?, ?, ?, ?, ?, 0, 'CREDITED', ?)`,
              ).bind(
                rewardId,
                customer.referred_by_user_id,
                order.vendor_id,
                customer.id,
                refCode,
                order.id,
                Number(order.gross_paise),
                commissionRebate,
                gstRebate,
                cashbackPaise,
                now,
              ),
              env.DB.prepare(
                `INSERT INTO vendor_settlement_ledger
                 (id, vendor_id, order_id, settlement_date, entry_type, gross_paise, commission_paise, gst_paise, net_delta_paise, settlement_status, created_at)
                 VALUES (?, ?, ?, ?, 'REFERRAL_BONUS', 0, ?, ?, ?, 'PENDING', ?)`,
              ).bind(
                `vsl_${crypto.randomUUID().slice(0, 12)}`,
                order.vendor_id,
                order.id,
                todayIst,
                -commissionRebate,
                -gstRebate,
                totalVendorDelta,
                now,
              ),
              env.DB.prepare(
                `UPDATE orders
                 SET referral_cost_paise = referral_cost_paise + ?,
                     platform_net_profit_paise = platform_net_profit_paise - ?,
                     updated_at = ?
                 WHERE id = ?`,
              ).bind(vendorReferralCostPaise, vendorReferralCostPaise, now, order.id),
            ]);
            referralRewardSettled = true;
            referralSummary = `Vendor referral credited: 0% commission + ₹${(cashbackPaise / 100).toFixed(2)} cashback`;
          }
        }
      } else {
        // Customer referral (RFUSR): 5% of qualifying order value up to 20 ChahCoins (₹20)
        const coinsBps = Math.max(0, Math.min(1000, Number(rules.customer_referral_coins_bps ?? '500')));
        const maxCoins = Math.max(1, Number(rules.customer_referral_max_coins ?? '20'));
        const rawRewardPaise = Math.round((Number(order.gross_paise) * coinsBps) / 10_000);
        const coinsAwarded = Math.min(maxCoins, Math.max(1, Math.floor(rawRewardPaise / 100)));
        const rewardId = `refr_${crypto.randomUUID().slice(0, 12)}`;

        const lockUser = await env.DB.prepare(
          `UPDATE users SET referral_reward_settled = 1, updated_at = ? WHERE id = ? AND referral_reward_settled = 0`,
        )
          .bind(now, customer.id)
          .run();

        if (lockUser.meta.changes && lockUser.meta.changes > 0) {
          const coinValuePaise = Math.max(10, Number(rules.chahcoin_value_paise ?? '100'));
          const customerReferralCostPaise = coinsAwarded * coinValuePaise;
          await env.DB.batch([
            env.DB.prepare(
              `INSERT INTO referral_rewards
               (id, referrer_user_id, referrer_role, referrer_vendor_id, referee_user_id, referral_code, order_id, order_gross_paise, commission_rebated_paise, gst_rebated_paise, cashback_paise, coins_awarded, status, created_at)
               VALUES (?, ?, 'CUSTOMER', NULL, ?, ?, ?, ?, 0, 0, 0, ?, 'CREDITED', ?)`,
            ).bind(
              rewardId,
              customer.referred_by_user_id,
              customer.id,
              refCode,
              order.id,
              Number(order.gross_paise),
              coinsAwarded,
              now,
            ),
            env.DB.prepare(
              `UPDATE wallets SET chahcoins_balance = chahcoins_balance + ?, updated_at = ? WHERE user_id = ?`,
            ).bind(coinsAwarded, now, customer.referred_by_user_id),
            env.DB.prepare(
              `INSERT INTO wallet_ledger_entries (id, user_id, idempotency_key, entry_type, delta_paise, delta_chahcoins, reference_id, description, created_at)
               VALUES (?, ?, ?, 'REFERRAL_REWARD', 0, ?, ?, ?, ?)`,
            ).bind(
              `wle_${crypto.randomUUID().slice(0, 12)}`,
              customer.referred_by_user_id,
              `ref_${rewardId}`,
              coinsAwarded,
              order.id,
              `Referral reward (+${coinsAwarded} ChahCoins) from friend's first ₹${(Number(order.gross_paise) / 100).toFixed(0)} order`,
              now,
            ),
            env.DB.prepare(
              `UPDATE orders
               SET referral_cost_paise = referral_cost_paise + ?,
                   platform_net_profit_paise = platform_net_profit_paise - ?,
                   updated_at = ?
               WHERE id = ?`,
            ).bind(customerReferralCostPaise, customerReferralCostPaise, now, order.id),
          ]);
          referralRewardSettled = true;
          referralSummary = `Customer referral credited: +${coinsAwarded} ChahCoins`;
        }
      }
    }
  }

  return { kulhadMilestoneUnlocked, referralRewardSettled, referralSummary };
}

export async function getReferralOverviewForUser(
  env: Env,
  userId: string,
  primaryRole: AppRole | string,
  rules: Record<string, string>,
): Promise<Record<string, unknown>> {
  const myCode = await ensureUserReferralCode(env, userId, primaryRole);
  const windowDays = Math.max(1, Number(rules.referral_window_days ?? '30'));
  const codeValidityDays = Math.max(30, Number(rules.referral_code_validity_days ?? '365'));
  const minOrderPaise = Math.max(1000, Number(rules.referral_min_order_paise ?? '10000'));
  const vendorCashbackBps = Number(rules.vendor_referral_cashback_bps ?? '500');
  const vendorMaxCashbackPaise = Number(rules.vendor_referral_max_cashback_paise ?? '2500');
  const customerCoinsBps = Number(rules.customer_referral_coins_bps ?? '500');
  const customerMaxCoins = Number(rules.customer_referral_max_coins ?? '20');
  const now = Date.now();

  const [me, referredCountRow, rewardsRes] = await Promise.all([
    env.DB.prepare(
      `SELECT created_at, referred_by_code, referred_by_role, referral_reward_settled FROM users WHERE id = ? LIMIT 1`,
    )
      .bind(userId)
      .first<{
        created_at: number;
        referred_by_code: string | null;
        referred_by_role: string | null;
        referral_reward_settled: number;
      }>(),
    env.DB.prepare(`SELECT COUNT(*) AS cnt FROM users WHERE referred_by_user_id = ?`)
      .bind(userId)
      .first<{ cnt: number }>(),
    env.DB.prepare(
      `SELECT r.id, r.referrer_role, r.order_gross_paise, r.commission_rebated_paise, r.gst_rebated_paise,
              r.cashback_paise, r.coins_awarded, r.status, r.created_at,
              COALESCE(u.full_name, 'ChahSamosa User') AS referee_name
       FROM referral_rewards r
       LEFT JOIN users u ON u.id = r.referee_user_id
       WHERE r.referrer_user_id = ?
       ORDER BY r.created_at DESC LIMIT 20`,
    )
      .bind(userId)
      .all<Record<string, unknown>>(),
  ]);

  const createdAt = Number(me?.created_at ?? now);
  const expiresAt = createdAt + windowDays * 24 * 60 * 60 * 1000;
  const myCodeExpiresAt = createdAt + codeValidityDays * 24 * 60 * 60 * 1000;
  const stillPotentiallyEligible =
    !me?.referred_by_code &&
    Number(me?.referral_reward_settled ?? 0) === 0 &&
    now <= expiresAt;
  const existingOrder = stillPotentiallyEligible
    ? await env.DB.prepare(`SELECT id FROM orders WHERE customer_id = ? AND status != 'CANCELLED' LIMIT 1`)
        .bind(userId)
        .first<{ id: string }>()
    : null;
  const canApplyCode = stillPotentiallyEligible && !existingOrder;

  const rewards = (rewardsRes.results ?? []) as Array<Record<string, unknown>>;
  const totalCashbackPaise = rewards.reduce((sum, r) => sum + Number(r.cashback_paise ?? 0), 0);
  const totalCommissionRebatedPaise = rewards.reduce(
    (sum, r) => sum + Number(r.commission_rebated_paise ?? 0) + Number(r.gst_rebated_paise ?? 0),
    0,
  );
  const totalCoinsEarned = rewards.reduce((sum, r) => sum + Number(r.coins_awarded ?? 0), 0);

  return {
    myReferralCode: myCode,
    myReferralCodeExpiresAt: myCodeExpiresAt,
    codeValidityDays,
    role: String(primaryRole).toUpperCase() === 'VENDOR' ? 'VENDOR' : 'CUSTOMER',
    appliedReferralCode: me?.referred_by_code ?? null,
    appliedReferralRole: me?.referred_by_role ?? null,
    referralRewardSettled: Number(me?.referral_reward_settled ?? 0),
    canApplyCode,
    applyWindowExpiresAt: expiresAt,
    minOrderPaise,
    windowDays,
    vendorCashbackBps,
    vendorMaxCashbackPaise,
    customerCoinsBps,
    customerMaxCoins,
    totalReferredUsers: Number(referredCountRow?.cnt ?? 0),
    qualifiedReferralsCount: rewards.length,
    totalCashbackPaise,
    totalCommissionRebatedPaise,
    totalCoinsEarned,
    recentRewards: rewards,
  };
}
