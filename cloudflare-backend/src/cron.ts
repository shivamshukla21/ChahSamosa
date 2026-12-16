import { getIstDateKey, getIstMonthKey } from './crypto';
import { executeTriggerPipeline, loadDynamicRules, processPendingTriggerRetries } from './pipeline';
import type { Env } from './types';

export async function handleScheduledCron(event: ScheduledController, env: Env): Promise<void> {
  const now = Date.now();

  // 1. Every 5 minutes: release expired locks, process WAITING/TO_BE_PROCESSED trigger retries, recompute anti-bypass alerts
  if (event.cron === '*/5 * * * *') {
    await releaseExpiredStockLocks(env, now);
    await releaseExpiredEntityLocks(env, now);
    await processPendingTriggerRetries(env, now);
    await evaluateVendorBypassRisk(env, now);
    return;
  }

  // 2. Nightly 11:30 PM IST (18:00 UTC): Run TRG_EOD_SETTLEMENT + auto-prune old traces to keep D1 storage lean
  if (event.cron === '0 18 * * *') {
    const rules = await loadDynamicRules(env);
    const todayIst = getIstDateKey(now);
    try {
      await executeTriggerPipeline({
        env,
        executionCtx: { waitUntil: () => undefined },
        execId: `exec_eod_${crypto.randomUUID().slice(0, 12)}`,
        triggerCode: 'TRG_EOD_SETTLEMENT',
        idempotencyKey: `cron_eod_${todayIst}`,
        userId: 'system_cron',
        userEmail: 'cron@chahsamosa.in',
        userName: 'Nightly 11:30 PM IST Cron',
        roles: ['OPS_ADMIN'],
        payload: { triggerMode: 'CRON', triggeredBy: 'CRON_1130PM_IST', settlementDate: todayIst },
        rules,
        state: {},
        allowDeferredRetry: true,
        isManualReplay: true,
      });
    } catch {
      // Failure trace & severity already persisted in trigger_execution_logs for Ops alert
    }
    await pruneOldLogs(env, now);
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

async function releaseExpiredEntityLocks(env: Env, now: number): Promise<void> {
  await env.DB.prepare(`DELETE FROM trigger_entity_locks WHERE expires_at <= ?`)
    .bind(now)
    .run()
    .catch(() => null);
}

async function pruneOldLogs(env: Env, now: number): Promise<void> {
  const sevenDaysAgo = now - 7 * 24 * 60 * 60 * 1000;
  const thirtyDaysAgo = now - 30 * 24 * 60 * 60 * 1000;
  const ninetyDaysAgo = now - 90 * 24 * 60 * 60 * 1000;

  await env.DB.batch([
    env.DB.prepare(
      `DELETE FROM trigger_execution_logs
       WHERE severity = 'INFO' AND execution_state = 'PROCESSED' AND created_at < ?`,
    ).bind(sevenDaysAgo),
    env.DB.prepare(
      `DELETE FROM trigger_execution_logs
       WHERE execution_state IN ('PROCESSED', 'FAILED', 'ROLLED_BACK') AND created_at < ?`,
    ).bind(thirtyDaysAgo),
    env.DB.prepare(`DELETE FROM ops_audit_logs WHERE created_at < ?`).bind(ninetyDaysAgo),
    env.DB.prepare(`DELETE FROM eod_run_logs WHERE created_at < ?`).bind(ninetyDaysAgo),
    env.DB.prepare(`DELETE FROM pending_razorpay_checkouts WHERE created_at < ?`).bind(sevenDaysAgo),
  ]).catch(() => null);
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
    if (row.nearby_opens < 20) {
      await env.DB.prepare(`UPDATE vendors SET bypass_risk_score = 0, bypass_flag_status = 'CLEAN' WHERE id = ? AND bypass_risk_score > 0`)
        .bind(row.vendor_id)
        .run();
      continue;
    }
    const conversionPct = Math.round((row.paid_orders / Math.max(row.nearby_opens, 1)) * 100);
    // Healthy conversion (>= 10%) = 0 risk (CLEAN). Only flag sustained near-counter (<100m) opens with <10% checkout conversion.
    const riskScore = conversionPct >= 10 ? 0 : Math.min(100, Math.round((10 - conversionPct) * 10));
    const status = riskScore >= 70 ? 'FLAGGED_BYPASS' : riskScore >= 40 ? 'WATCH' : 'CLEAN';
    await env.DB.prepare(`UPDATE vendors SET bypass_risk_score = ?, bypass_flag_status = ? WHERE id = ?`)
      .bind(riskScore, status, row.vendor_id)
      .run();
  }
}

async function runMonthEndLeaderboardRewards(env: Env, now: number): Promise<void> {
  const prevMonthKey = getIstMonthKey(now - 3 * 24 * 60 * 60 * 1000);
  const rules = await loadDynamicRules(env);
  const top1Coins = Number(rules.monthly_chahsamrat_top1_coins ?? '50');
  const top2Coins = Number(rules.monthly_chahsamrat_top2_coins ?? '30');
  const top3Coins = Number(rules.monthly_chahsamrat_top3_coins ?? '20');
  const top5Coins = Number(rules.monthly_chahsamrat_top5_coins ?? rules.monthly_chahsamrat_top10_coins ?? '10');

  const topCustomers = await env.DB.prepare(
    `SELECT user_id, zone_id, points FROM monthly_customer_scores
     WHERE month_key = ? AND points > 0 ORDER BY points DESC LIMIT 5`,
  )
    .bind(prevMonthKey)
    .all<{ user_id: string; zone_id: string; points: number }>();

  const winners = topCustomers.results ?? [];
  for (let i = 0; i < winners.length; i++) {
    const winner = winners[i];
    const rewardCoins = i === 0 ? top1Coins : i === 1 ? top2Coins : i === 2 ? top3Coins : top5Coins;
    if (rewardCoins <= 0) continue;
    await env.DB.prepare(`UPDATE wallets SET chahcoins_balance = chahcoins_balance + ?, updated_at = ? WHERE user_id = ?`)
      .bind(rewardCoins, now, winner.user_id)
      .run();
  }

  // Golden Kulhad Tapri: Top 3 earn 3 days of 0% commission;
  // Free Branded Kulhad Cups (+500) require 500 monthly SERVED orders with >= 100 orders >= ₹100 (awarded once per month)
  const topVendors = await env.DB.prepare(
    `SELECT vendor_id FROM monthly_vendor_scores WHERE month_key = ? ORDER BY score DESC LIMIT 3`,
  )
    .bind(prevMonthKey)
    .all<{ vendor_id: string }>();

  const threeDaysAhead = now + 3 * 24 * 60 * 60 * 1000;
  for (const vendor of topVendors.results ?? []) {
    await env.DB.prepare(
      `UPDATE vendors SET zero_commission_until = ? WHERE id = ?`,
    )
      .bind(threeDaysAhead, vendor.vendor_id)
      .run();
  }

  // Month-end safety net: credit +500 cups for any qualifying vendor that crossed 500 + 100 >= ₹100 and hasn't been awarded yet
  const ordersTarget = Math.max(1, Number(rules.kulhad_monthly_orders_target ?? '500'));
  const highValueTarget = Math.max(1, Number(rules.kulhad_monthly_high_value_orders_target ?? '100'));
  const qualifying = await env.DB.prepare(
    `SELECT vendor_id FROM monthly_vendor_scores
     WHERE month_key = ? AND verified_orders >= ? AND high_value_orders >= ? AND cup_milestone_awarded = 0`,
  )
    .bind(prevMonthKey, ordersTarget, highValueTarget)
    .all<{ vendor_id: string }>();

  for (const row of qualifying.results ?? []) {
    const res = await env.DB.prepare(
      `UPDATE monthly_vendor_scores SET cup_milestone_awarded = 1
       WHERE month_key = ? AND vendor_id = ? AND cup_milestone_awarded = 0`,
    )
      .bind(prevMonthKey, row.vendor_id)
      .run();
    if (res.meta.changes && res.meta.changes > 0) {
      await env.DB.prepare(`UPDATE vendors SET free_cup_credits = free_cup_credits + 500, updated_at = ? WHERE id = ?`)
        .bind(now, row.vendor_id)
        .run();
    }
  }
}
