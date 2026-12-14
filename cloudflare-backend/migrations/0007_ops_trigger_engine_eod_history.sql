-- ChahSamosa Migration 0007:
-- 1. Trigger State Machine (TO_BE_PROCESSED / UNDER_PROCESSING / WAITING / PROCESSED / ROLLED_BACK / FAILED)
--    + Severity (CRITICAL / WARNING / INFO) + Entity Locks (zero rush-hour conflicts) + Replay payload
-- 2. Ops Audit Logs & EOD Run History Logs (tracks every nightly 11:30 PM IST & manual EOD run)
-- 3. Remove retired TRG_WALLET_TOPUP & seed 4 new production triggers (total 6 triggers)

ALTER TABLE trigger_execution_logs ADD COLUMN severity TEXT NOT NULL DEFAULT 'INFO';
ALTER TABLE trigger_execution_logs ADD COLUMN execution_state TEXT NOT NULL DEFAULT 'PROCESSED';
ALTER TABLE trigger_execution_logs ADD COLUMN entity_lock_key TEXT;
ALTER TABLE trigger_execution_logs ADD COLUMN payload_json TEXT;
ALTER TABLE trigger_execution_logs ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE trigger_execution_logs ADD COLUMN max_retries INTEGER NOT NULL DEFAULT 3;
ALTER TABLE trigger_execution_logs ADD COLUMN next_retry_at INTEGER;
ALTER TABLE trigger_execution_logs ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS trigger_entity_locks (
  lock_key TEXT PRIMARY KEY,
  exec_id TEXT NOT NULL,
  trigger_code TEXT NOT NULL,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS ops_audit_logs (
  id TEXT PRIMARY KEY,
  admin_user_id TEXT NOT NULL,
  admin_name TEXT NOT NULL,
  action_type TEXT NOT NULL,
  target_id TEXT NOT NULL,
  severity TEXT NOT NULL DEFAULT 'INFO',
  summary TEXT NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS eod_run_logs (
  run_id TEXT PRIMARY KEY,
  settlement_date TEXT NOT NULL,
  trigger_mode TEXT NOT NULL,
  triggered_by TEXT NOT NULL,
  status TEXT NOT NULL,
  settled_count INTEGER NOT NULL DEFAULT 0,
  skipped_kyc_count INTEGER NOT NULL DEFAULT 0,
  skipped_no_route_count INTEGER NOT NULL DEFAULT 0,
  failed_api_count INTEGER NOT NULL DEFAULT 0,
  total_settled_paise INTEGER NOT NULL DEFAULT 0,
  details_json TEXT NOT NULL DEFAULT '[]',
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_exec_logs_state_retry ON trigger_execution_logs(execution_state, next_retry_at);
CREATE INDEX IF NOT EXISTS idx_exec_logs_severity_created ON trigger_execution_logs(severity, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ops_audit_created ON ops_audit_logs(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_eod_runs_created ON eod_run_logs(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_vendor_date ON orders(vendor_id, settlement_date, created_at DESC);

-- Clean up retired cash-wallet trigger (replaced by RBI-compliant ChahPass Direct UPI)
DELETE FROM trigger_service_pipeline WHERE trigger_code = 'TRG_WALLET_TOPUP';
DELETE FROM triggers_master WHERE trigger_code = 'TRG_WALLET_TOPUP';

-- Seed 4 new production triggers (total 6 triggers across checkout, cancel/refund, serve, ChahPass, fresh batch, and EOD)
INSERT OR REPLACE INTO triggers_master (trigger_code, name, description, is_active, rollback_strategy) VALUES
('TRG_ORDER_CANCEL_REFUND', 'Order Cancel & Instant Refund Saga', 'Validates cancellation eligibility, initiates Razorpay auto-capture refund, restores stock & ChahCoins, voids ledger and updates vendor board', 1, 'SAGA_REVERSE'),
('TRG_CHAHPASS_ACTIVATE', 'ChahPass 30-Day Membership Activation', 'Verifies Razorpay UPI payment, extends ChahPass validity by 30 days with +25 bonus ChahCoins, and logs immutable wallet ledger entry', 1, 'SAGA_REVERSE'),
('TRG_ORDER_SERVED', 'Order Served & Settlement Confirmation', 'Marks pickup token SERVED after counter verification, confirms vendor EOD eligibility, and broadcasts live board update', 1, 'NONE'),
('TRG_EOD_SETTLEMENT', 'Nightly & Manual EOD Vendor Settlement', 'Batches eligible pending vendor ledgers, executes Razorpay Route transfers with double-payout locking, records payout batches, and emails statements', 1, 'NONE');

INSERT OR REPLACE INTO services_registry (service_code, handler_key, description, timeout_ms, max_retries, is_critical, supports_rollback) VALUES
('SVC_CANCEL_ELIGIBILITY', 'CancelEligibilityCheck', 'Verifies customer/vendor ownership and order state before cancellation', 1500, 0, 1, 0),
('SVC_CANCEL_RZP_REFUND', 'CancelRazorpayRefund', 'Auto-captures authorized payment if needed and executes Razorpay refund', 5000, 2, 1, 0),
('SVC_CANCEL_RESTORE', 'CancelRestoreStockCoins', 'Marks order CANCELLED/REFUNDED, voids pending vendor ledger, restores stock & ChahCoins', 3000, 1, 1, 0),
('SVC_CANCEL_BROADCAST', 'CancelLedgerAndBroadcast', 'Purges menu KV cache and broadcasts ORDER_STATUS_CHANGED via Durable Object', 2000, 0, 0, 0),
('SVC_CHAHPASS_VERIFY', 'ChahPassPaymentVerify', 'Verifies Razorpay HMAC signature and prevents duplicate ChahPass payment replay', 3000, 0, 1, 0),
('SVC_CHAHPASS_CREDIT', 'ChahPassCreditValidity', 'Extends wallet chahpass_expires_at by 30 days and credits +25 bonus ChahCoins', 3000, 1, 1, 1),
('SVC_ORDER_SERVE_UPDATE', 'OrderServeStatusUpdate', 'Validates vendor ownership & token match and updates order status to SERVED', 2500, 1, 1, 0),
('SVC_ORDER_SERVE_BROADCAST', 'OrderServePostSync', 'Broadcasts SERVED status to VendorTokenBoardDO WebSocket listeners', 2000, 0, 0, 0),
('SVC_EOD_EXECUTE_BATCH', 'EodExecuteSettlementBatch', 'Executes locked Razorpay Route EOD transfers, records payout batches, emails statements, and logs run health', 15000, 1, 1, 0);

INSERT OR REPLACE INTO trigger_service_pipeline (id, trigger_code, service_code, step_order, is_enabled, config_json) VALUES
('stp_cancel_1', 'TRG_ORDER_CANCEL_REFUND', 'SVC_CANCEL_ELIGIBILITY', 1, 1, '{}'),
('stp_cancel_2', 'TRG_ORDER_CANCEL_REFUND', 'SVC_CANCEL_RZP_REFUND', 2, 1, '{}'),
('stp_cancel_3', 'TRG_ORDER_CANCEL_REFUND', 'SVC_CANCEL_RESTORE', 3, 1, '{}'),
('stp_cancel_4', 'TRG_ORDER_CANCEL_REFUND', 'SVC_CANCEL_BROADCAST', 4, 1, '{}'),
('stp_pass_1', 'TRG_CHAHPASS_ACTIVATE', 'SVC_CHAHPASS_VERIFY', 1, 1, '{}'),
('stp_pass_2', 'TRG_CHAHPASS_ACTIVATE', 'SVC_CHAHPASS_CREDIT', 2, 1, '{"validityDays":30,"bonusCoins":25}'),
('stp_serve_1', 'TRG_ORDER_SERVED', 'SVC_ORDER_SERVE_UPDATE', 1, 1, '{}'),
('stp_serve_2', 'TRG_ORDER_SERVED', 'SVC_ORDER_SERVE_BROADCAST', 2, 1, '{}'),
('stp_eod_1', 'TRG_EOD_SETTLEMENT', 'SVC_EOD_EXECUTE_BATCH', 1, 1, '{}');
