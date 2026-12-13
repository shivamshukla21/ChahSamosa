import { getIstDateKey, getIstMonthKey } from './crypto';
import { executeRazorpayRouteTransfer } from './razorpay';
import type { Env } from './types';

export async function handleScheduledCron(event: ScheduledController, env: Env): Promise<void> {
  const now = Date.now();

  // 1. Every 5 minutes: release expired stock locks + recompute anti-bypass conversion alerts
  if (event.cron === '*/5 * * * *') {
    await releaseExpiredStockLocks(env, now);
    await evaluateVendorBypassRisk(env, now);
    return;
  }

  // 2. Nightly 11:30 PM IST (18:00 UTC): Real Razorpay Route transfers for KYC-verified linked vendors
  if (event.cron === '0 18 * * *') {
    await runNightlyVendorSettlement(env, now);
    return;
  }

  // 3. Month-End (1st of month): Award ChahSamrat ChahCoins & Golden Kulhad 0%-commission + Free Cups
  if (event.cron === '30 18 1 * *') {
    await runMonthEndLeaderboardRewards(env, now);
  }
}

async function releaseExpiredStockLocks(env: Env, now: number): Promise<void> {
  const expired = await env.DB.prepare(
    `SELECT id, menu_item_id, qty FROM stock_locks WHERE status = 'LOCKED' AND expires_at <= ? LIMIT 100`,
  )
    .bind(now)
    .all<{ id: string; menu_item_id: string; qty: number }>();

  for (const lock of expired.results ?? []) {
    await env.DB.batch([
      env.DB.prepare(`UPDATE stock_locks SET status = 'RELEASED' WHERE id = ? AND status = 'LOCKED'`).bind(lock.id),
      env.DB.prepare(`UPDATE menu_items SET stock_qty = stock_qty + ?, updated_at = ? WHERE id = ?`).bind(
        lock.qty,
        now,
        lock.menu_item_id,
      ),
    ]);
  }
}

async function evaluateVendorBypassRisk(env: Env, now: number): Promise<void> {
  const since = now - 24 * 60 * 60 * 1000;
  const stats = await env.DB.prepare(
    `SELECT vendor_id,
            SUM(CASE WHEN event_type IN ('MENU_VIEW', 'QR_SCAN') AND distance_meters <= 100 THEN 1 ELSE 0 END) AS nearby_opens,
            SUM(CASE WHEN event_type = 'PAID_ORDER' THEN 1 ELSE 0 END) AS paid_orders
     FROM vendor_engagement_events
     WHERE created_at >= ?
     GROUP BY vendor_id`,
  )
    .bind(since)
    .all<{ vendor_id: string; nearby_opens: number; paid_orders: number }>();

  for (const row of stats.results ?? []) {
    if (row.nearby_opens < 15) continue;
    const conversionPct = Math.round((row.paid_orders / Math.max(row.nearby_opens, 1)) * 100);
    const riskScore = conversionPct < 8 ? Math.min(100, 100 - conversionPct * 6) : Math.max(0, 25 - conversionPct);
    const status = riskScore >= 70 ? 'FLAGGED_BYPASS' : riskScore >= 40 ? 'WATCH' : 'CLEAN';
    await env.DB.prepare(`UPDATE vendors SET bypass_risk_score = ?, bypass_flag_status = ? WHERE id = ?`)
      .bind(riskScore, status, row.vendor_id)
      .run();
  }
}

async function runNightlyVendorSettlement(env: Env, now: number): Promise<void> {
  const settlementDate = getIstDateKey(now);
  const pendingVendors = await env.DB.prepare(
    `SELECT l.vendor_id,
            v.payout_vpa,
            v.razorpay_account_id,
            v.name AS vendor_name,
            u.email AS owner_email,
            COUNT(CASE WHEN l.entry_type = 'ORDER_PAYABLE' THEN 1 END) AS order_count,
            SUM(l.gross_paise) AS total_gross_paise,
            SUM(l.commission_paise) AS total_commission_paise,
            SUM(l.gst_paise) AS total_gst_paise,
            SUM(CASE WHEN l.entry_type = 'REFERRAL_BONUS' THEN l.net_delta_paise ELSE 0 END) AS total_bonus_paise,
            SUM(l.net_delta_paise) AS net_payout_paise
     FROM vendor_settlement_ledger l
     JOIN vendors v ON v.id = l.vendor_id
     JOIN users u ON u.id = v.owner_user_id
     WHERE l.settlement_status = 'PENDING'
       AND l.settlement_date <= ?
       AND v.kyc_status = 'VERIFIED'
     GROUP BY l.vendor_id
     HAVING net_payout_paise > 0`,
  )
    .bind(settlementDate)
    .all<{
      vendor_id: string;
      payout_vpa: string;
      razorpay_account_id: string | null;
      vendor_name: string;
      owner_email: string | null;
      order_count: number;
      total_gross_paise: number;
      total_commission_paise: number;
      total_gst_paise: number;
      total_bonus_paise: number;
      net_payout_paise: number;
    }>();

  for (const row of pendingVendors.results ?? []) {
    const linkedAccountId = (row.razorpay_account_id ?? '').trim();
    if (!linkedAccountId.startsWith('acc_')) {
      // Honest accounting: never fabricate fake UTRs; keep ledger PENDING until Razorpay Route linked account is configured
      continue;
    }

    const transfer = await executeRazorpayRouteTransfer(env, linkedAccountId, row.net_payout_paise, {
      vendor_id: row.vendor_id,
      settlement_date: settlementDate,
    });
    if (!transfer) {
      continue;
    }

    const batchId = `batch_${crypto.randomUUID().slice(0, 12)}`;
    const idempotencyKey = `payout_${row.vendor_id}_${settlementDate}`;

    await env.DB.batch([
      env.DB.prepare(
        `INSERT OR IGNORE INTO vendor_payout_batches
         (batch_id, idempotency_key, vendor_id, settlement_date, order_count, total_gross_paise,
          total_commission_paise, total_gst_paise, total_bonus_paise, net_payout_paise, payout_vpa,
          utr_number, route_transfer_id, status, created_at, settled_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SETTLED', ?, ?)`,
      ).bind(
        batchId,
        idempotencyKey,
        row.vendor_id,
        settlementDate,
        row.order_count,
        row.total_gross_paise,
        row.total_commission_paise,
        row.total_gst_paise,
        row.total_bonus_paise,
        row.net_payout_paise,
        row.payout_vpa,
        transfer.transferId,
        transfer.transferId,
        now,
        now,
      ),
      env.DB.prepare(
        `UPDATE vendor_settlement_ledger
         SET settlement_status = 'SETTLED', payout_batch_id = ?
         WHERE vendor_id = ? AND settlement_status = 'PENDING' AND settlement_date <= ?`,
      ).bind(batchId, row.vendor_id, settlementDate),
    ]);

    if (env.RESEND_API_KEY && row.owner_email) {
      await fetch('https://api.resend.com/emails', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${env.RESEND_API_KEY}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          from: env.RESEND_FROM_EMAIL || 'ChahSamosa <onboarding@resend.dev>',
          to: [row.owner_email],
          subject: `ChahSamosa Route Settlement (${settlementDate}) — ₹${(row.net_payout_paise / 100).toFixed(2)} Transferred`,
          html: `<h2>${row.vendor_name} — Daily Razorpay Route Settlement</h2>
                 <p>Date: ${settlementDate} | Orders: ${row.order_count}</p>
                 <p>Gross Sales: ₹${(row.total_gross_paise / 100).toFixed(2)}<br/>
                    Platform Commission: -₹${(row.total_commission_paise / 100).toFixed(2)}<br/>
                    GST on Commission: -₹${(row.total_gst_paise / 100).toFixed(2)}<br/>
                    Promo / Referral Credits: +₹${(row.total_bonus_paise / 100).toFixed(2)}<br/>
                    <strong>Net Transferred via Razorpay Route (${linkedAccountId}): ₹${(row.net_payout_paise / 100).toFixed(2)}</strong><br/>
                    Transfer ID: ${transfer.transferId}</p>`,
        }),
      }).catch(() => undefined);
    }
  }
}

async function runMonthEndLeaderboardRewards(env: Env, now: number): Promise<void> {
  const prevMonthKey = getIstMonthKey(now - 3 * 24 * 60 * 60 * 1000);
  const topCustomers = await env.DB.prepare(
    `SELECT user_id, zone_id, points FROM monthly_customer_scores
     WHERE month_key = ? ORDER BY points DESC LIMIT 10`,
  )
    .bind(prevMonthKey)
    .all<{ user_id: string; zone_id: string; points: number }>();

  for (const winner of topCustomers.results ?? []) {
    await env.DB.prepare(`UPDATE wallets SET chahcoins_balance = chahcoins_balance + 150, updated_at = ? WHERE user_id = ?`)
      .bind(now, winner.user_id)
      .run();
  }

  // Golden Kulhad Tapri: 3 days of 0% commission + 500 free branded cups
  const topVendors = await env.DB.prepare(
    `SELECT vendor_id FROM monthly_vendor_scores WHERE month_key = ? ORDER BY score DESC LIMIT 3`,
  )
    .bind(prevMonthKey)
    .all<{ vendor_id: string }>();

  const threeDaysAhead = now + 3 * 24 * 60 * 60 * 1000;
  for (const vendor of topVendors.results ?? []) {
    await env.DB.prepare(
      `UPDATE vendors SET zero_commission_until = ?, free_cup_credits = free_cup_credits + 500 WHERE id = ?`,
    )
      .bind(threeDaysAhead, vendor.vendor_id)
      .run();
  }
}
