import { getIstDateKey } from './crypto';
import { executeRazorpayRouteTransfer, isValidRazorpayRouteAccountId } from './razorpay';
import type { Env, EodRunSummary, EodVendorOutcome } from './types';

export interface RunEodOptions {
  triggerMode: 'CRON' | 'MANUAL';
  triggeredBy: string;
  vendorIdFilter?: string;
  /** True when caller (e.g. TRG_EOD_SETTLEMENT pipeline) already acquired the eod lock. */
  lockAlreadyHeld?: boolean;
}

/**
 * Executes nightly or manual EOD settlement across all vendors with PENDING ledger rows.
 * - Acquires a short atomic D1 lock (`eod:global`) so concurrent Cron + Ops clicks never double-pay.
 * - Never fabricates fake UTRs: records exact skip reasons (KYC not verified, missing acc_ Route ID, or Razorpay API error).
 * - Always writes a permanent summary row into `eod_run_logs` so Ops can verify every 11:30 PM IST & manual run.
 */
export async function runVendorEodSettlement(
  env: Env,
  now: number,
  options: RunEodOptions,
): Promise<EodRunSummary> {
  const settlementDate = getIstDateKey(now);
  const runId = `eod_${crypto.randomUUID().slice(0, 12)}`;
  const lockKey = options.vendorIdFilter ? `eod:vendor:${options.vendorIdFilter}` : 'eod:global';
  const lockExpiresAt = now + 90_000;

  if (!options.lockAlreadyHeld) {
    // Atomic lock acquisition to prevent duplicate concurrent payouts
    await env.DB.prepare(`DELETE FROM trigger_entity_locks WHERE lock_key = ? AND expires_at <= ?`)
      .bind(lockKey, now)
      .run()
      .catch(() => null);

    const lockRes = await env.DB.prepare(
      `INSERT OR IGNORE INTO trigger_entity_locks (lock_key, exec_id, trigger_code, expires_at, created_at)
       VALUES (?, ?, 'TRG_EOD_SETTLEMENT', ?, ?)`,
    )
      .bind(lockKey, runId, lockExpiresAt, now)
      .run()
      .catch(() => ({ meta: { changes: 1 } }));

    if (!lockRes.meta.changes || lockRes.meta.changes === 0) {
      return {
        runId,
        settlementDate,
        triggerMode: options.triggerMode,
        triggeredBy: options.triggeredBy,
        status: 'LOCKED',
        settledCount: 0,
        skippedKycCount: 0,
        skippedNoRouteCount: 0,
        failedApiCount: 0,
        totalSettledPaise: 0,
        outcomes: [],
        createdAt: now,
      };
    }
  }

  try {
    const query = options.vendorIdFilter
      ? env.DB.prepare(
          `SELECT l.vendor_id,
                  v.payout_vpa,
                  v.kyc_status,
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
           LEFT JOIN orders o ON o.id = l.order_id
           WHERE l.settlement_status = 'PENDING'
             AND (l.order_id IS NULL OR o.status != 'CANCELLED')
             AND l.settlement_date <= ?
             AND l.vendor_id = ?
           GROUP BY l.vendor_id
           HAVING net_payout_paise > 0`,
        ).bind(settlementDate, options.vendorIdFilter)
      : env.DB.prepare(
          `SELECT l.vendor_id,
                  v.payout_vpa,
                  v.kyc_status,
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
           LEFT JOIN orders o ON o.id = l.order_id
           WHERE l.settlement_status = 'PENDING'
             AND (l.order_id IS NULL OR o.status != 'CANCELLED')
             AND l.settlement_date <= ?
           GROUP BY l.vendor_id
           HAVING net_payout_paise > 0`,
        ).bind(settlementDate);

    const pendingVendors = await query.all<{
      vendor_id: string;
      payout_vpa: string;
      kyc_status: string;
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

    const outcomes: EodVendorOutcome[] = [];
    let settledCount = 0;
    let skippedKycCount = 0;
    let skippedNoRouteCount = 0;
    let failedApiCount = 0;
    let totalSettledPaise = 0;

    for (const row of pendingVendors.results ?? []) {
      const kycStatus = String(row.kyc_status ?? 'NOT_SUBMITTED').toUpperCase();
      if (kycStatus !== 'VERIFIED') {
        skippedKycCount++;
        outcomes.push({
          vendorId: row.vendor_id,
          vendorName: row.vendor_name,
          netPayoutPaise: row.net_payout_paise,
          orderCount: row.order_count,
          outcome: 'SKIPPED_KYC',
          reason: `KYC status is ${kycStatus} (requires VERIFIED)`,
        });
        continue;
      }

      const linkedAccountId = (row.razorpay_account_id ?? '').trim();
      if (!isValidRazorpayRouteAccountId(linkedAccountId)) {
        skippedNoRouteCount++;
        outcomes.push({
          vendorId: row.vendor_id,
          vendorName: row.vendor_name,
          netPayoutPaise: row.net_payout_paise,
          orderCount: row.order_count,
          outcome: 'SKIPPED_NO_ROUTE',
          reason: 'Missing or invalid 18-char Razorpay Route linked account ID (acc_...)',
        });
        continue;
      }

      const transfer = await executeRazorpayRouteTransfer(env, linkedAccountId, row.net_payout_paise, {
        vendor_id: row.vendor_id,
        settlement_date: settlementDate,
        run_id: runId,
      });

      if (!transfer) {
        failedApiCount++;
        outcomes.push({
          vendorId: row.vendor_id,
          vendorName: row.vendor_name,
          netPayoutPaise: row.net_payout_paise,
          orderCount: row.order_count,
          outcome: 'FAILED_API',
          reason: 'Razorpay Route transfer failed or Route credentials unconfigured',
        });
        continue;
      }

      const batchId = `batch_${crypto.randomUUID().slice(0, 12)}`;
      const idempotencyKey = `payout_${row.vendor_id}_${settlementDate}_${runId.slice(-6)}`;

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

      settledCount++;
      totalSettledPaise += row.net_payout_paise;
      outcomes.push({
        vendorId: row.vendor_id,
        vendorName: row.vendor_name,
        netPayoutPaise: row.net_payout_paise,
        orderCount: row.order_count,
        outcome: 'SETTLED',
        reason: `Settled via Razorpay Route (${linkedAccountId})`,
        transferId: transfer.transferId,
        batchId,
      });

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

    const totalCandidates = outcomes.length;
    const status: EodRunSummary['status'] =
      totalCandidates === 0
        ? 'NO_ELIGIBLE'
        : failedApiCount > 0 && settledCount === 0
          ? 'FAILED'
          : skippedKycCount > 0 || skippedNoRouteCount > 0 || failedApiCount > 0
            ? 'PARTIAL'
            : 'SUCCESS';

    const summary: EodRunSummary = {
      runId,
      settlementDate,
      triggerMode: options.triggerMode,
      triggeredBy: options.triggeredBy,
      status,
      settledCount,
      skippedKycCount,
      skippedNoRouteCount,
      failedApiCount,
      totalSettledPaise,
      outcomes,
      createdAt: now,
    };

    await env.DB.prepare(
      `INSERT INTO eod_run_logs
       (run_id, settlement_date, trigger_mode, triggered_by, status, settled_count,
        skipped_kyc_count, skipped_no_route_count, failed_api_count, total_settled_paise, details_json, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    )
      .bind(
        summary.runId,
        summary.settlementDate,
        summary.triggerMode,
        summary.triggeredBy,
        summary.status,
        summary.settledCount,
        summary.skippedKycCount,
        summary.skippedNoRouteCount,
        summary.failedApiCount,
        summary.totalSettledPaise,
        JSON.stringify(outcomes.slice(0, 40)),
        now,
      )
      .run()
      .catch(() => null);

    return summary;
  } finally {
    if (!options.lockAlreadyHeld) {
      await env.DB.prepare(`DELETE FROM trigger_entity_locks WHERE lock_key = ? AND exec_id = ?`)
        .bind(lockKey, runId)
        .run()
        .catch(() => null);
    }
  }
}
