-- ChahSamosa Migration 0005:
-- 1. RBI-Compliant Razorpay Route Linked Account ID on vendors (direct split settlement, zero pooling)
-- 2. ChahPass Membership expiry on wallets (replaces open cash wallet -> 0% RBI PPI risk)
-- 3. ChahCoins redemption, Route transfer tracking, and Refund ID on orders
-- 4. Anti-bypass vendor-friendly pricing rules (Discovery vs Repeat commission + ChahPass)

ALTER TABLE vendors ADD COLUMN razorpay_account_id TEXT;

ALTER TABLE wallets ADD COLUMN chahpass_expires_at INTEGER NOT NULL DEFAULT 0;

ALTER TABLE orders ADD COLUMN chahcoins_redeemed INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN route_transfer_id TEXT;
ALTER TABLE orders ADD COLUMN refund_id TEXT;

ALTER TABLE vendor_payout_batches ADD COLUMN route_transfer_id TEXT;

INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('chahpass_monthly_price_paise', '9900', 'ChahPass 30-day membership price in paise (₹99)', strftime('%s','now') * 1000),
  ('chahpass_per_order_discount_paise', '500', 'Instant ChahPass discount per qualifying order ≥ ₹25 (₹5)', strftime('%s','now') * 1000),
  ('chahcoins_redeem_max_pct', '20', 'Max percentage of order payable via ChahCoins loyalty points', strftime('%s','now') * 1000),
  ('discovery_order_commission_bps', '800', 'Commission bps on a customer first discovery order at a Tapri (8%)', strftime('%s','now') * 1000),
  ('repeat_order_commission_bps', '200', 'Low-friction repeat customer commission bps to stop UPI bypass (2%)', strftime('%s','now') * 1000);
