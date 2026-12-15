-- Migration 0010: Bulletproof Checkout Recovery, Trace Dismiss, Cancelled Ledger Cleanup & Tighter Instant Discounts

-- 1. Persist Razorpay checkout cart intent before native UPI opens so back-press/app-kill never loses a paid order
CREATE TABLE IF NOT EXISTS pending_razorpay_checkouts (
  razorpay_order_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  purpose TEXT NOT NULL DEFAULT 'ORDER',
  vendor_id TEXT,
  amount_paise INTEGER NOT NULL,
  idempotency_key TEXT NOT NULL,
  payload_json TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'PENDING',
  recovered_order_id TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_pending_rzp_user_status
  ON pending_razorpay_checkouts(user_id, status, created_at DESC);

-- 2. Allow Ops to dismiss/hide resolved individual traces without deleting historical audit integrity
ALTER TABLE trigger_execution_logs ADD COLUMN is_dismissed INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_traces_dismissed_created
  ON trigger_execution_logs(is_dismissed, created_at DESC);

-- 3. Backfill safety cleanup: ensure ALL cancelled orders have VOIDED settlement ledger rows
UPDATE vendor_settlement_ledger
SET settlement_status = 'VOIDED'
WHERE order_id IN (SELECT id FROM orders WHERE status = 'CANCELLED')
  AND settlement_status != 'VOIDED';

-- 4. Tighten instant discounts (protect platform unit economics while keeping ChahCoins redemption intact)
--    - ChahPass: 3% instant off (cap Rs 10/order) on orders >= Rs 25
--    - Non-ChahPass: 0.5% instant off (50 bps, cap 50p/order) on Rs 25-49 and >= Rs 75
--    - Monthly Leaderboard: Top 5 customers & Top 5 vendors
INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('chahpass_discount_bps', '300', 'Active ChahPass instant discount in bps (300 = 3% off on orders >= Rs 25)', strftime('%s','now') * 1000),
  ('chahpass_max_discount_paise', '1000', 'Maximum ChahPass instant discount cap per order in paise (1000 = Rs 10)', strftime('%s','now') * 1000),
  ('non_pass_instant_discount_bps', '50', 'Non-ChahPass instant discount in bps (50 = 0.5% off on Rs 25-49 and >= Rs 75)', strftime('%s','now') * 1000),
  ('non_pass_instant_max_paise', '50', 'Maximum Non-ChahPass instant discount per order in paise (50 = Rs 0.50)', strftime('%s','now') * 1000),
  ('monthly_chahsamrat_top5_coins', '10', 'Monthly ChahCoins awarded to #4-#5 Top 5 ChahSamrat customers (#1=50, #2=30, #3=20)', strftime('%s','now') * 1000);
