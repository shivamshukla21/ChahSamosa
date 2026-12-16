-- Migration 0012: V4.0 Role-Based Referrals (RFVND / RFUSR), Kulhad 500+100 Monthly Milestone,
-- Pluggable 0% MDR UPI Intent Payment Provider & Composite Covering D1 Indexes

-- 1. Permanent Role-Based Referral Columns on users
--    Every user keeps their own referral_code (RFVNDxxxxxx / RFUSRxxxxxx) forever for unlimited referrals.
--    A newly joined user can apply someone else's code AT MOST ONCE within 30 days & before their first paid order.
ALTER TABLE users ADD COLUMN referral_code TEXT;
ALTER TABLE users ADD COLUMN referred_by_user_id TEXT;
ALTER TABLE users ADD COLUMN referred_by_code TEXT;
ALTER TABLE users ADD COLUMN referred_by_role TEXT;
ALTER TABLE users ADD COLUMN referred_at INTEGER;
ALTER TABLE users ADD COLUMN referral_reward_settled INTEGER NOT NULL DEFAULT 0;

-- 2. Immutable Referral Rewards Ledger
CREATE TABLE IF NOT EXISTS referral_rewards (
  id TEXT PRIMARY KEY,
  referrer_user_id TEXT NOT NULL,
  referrer_role TEXT NOT NULL, -- 'VENDOR' | 'CUSTOMER'
  referrer_vendor_id TEXT,
  referee_user_id TEXT NOT NULL UNIQUE, -- Strict one-time reward per referred user ever
  referral_code TEXT NOT NULL,
  order_id TEXT NOT NULL,
  order_gross_paise INTEGER NOT NULL,
  commission_rebated_paise INTEGER NOT NULL DEFAULT 0,
  gst_rebated_paise INTEGER NOT NULL DEFAULT 0,
  cashback_paise INTEGER NOT NULL DEFAULT 0,
  coins_awarded INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'CREDITED',
  created_at INTEGER NOT NULL
);

-- 3. Kulhad Free Branded Cups Monthly Qualification Tracking (500 SERVED orders + >= 100 orders of >= Rs 100)
ALTER TABLE monthly_vendor_scores ADD COLUMN high_value_orders INTEGER NOT NULL DEFAULT 0;
ALTER TABLE monthly_vendor_scores ADD COLUMN cup_milestone_awarded INTEGER NOT NULL DEFAULT 0;

-- 4. Multi-Provider UPI Intent Checkout Tracking on pending checkouts
ALTER TABLE pending_razorpay_checkouts ADD COLUMN payment_provider TEXT NOT NULL DEFAULT 'RAZORPAY_UPI_INTENT';
ALTER TABLE pending_razorpay_checkouts ADD COLUMN upi_intent_uri TEXT;
ALTER TABLE pending_razorpay_checkouts ADD COLUMN provider_order_ref TEXT;

-- 5. Dynamic Ops Platform Rules for V4.0
INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('active_payment_provider', 'RAZORPAY_UPI_INTENT', 'Active checkout PG: RAZORPAY_UPI_INTENT | PHONEPE_UPI | CASHFREE_UPI', strftime('%s','now') * 1000),
  ('preorder_convenience_fee_paise', '0', 'Optional Pre-Order convenience fee in paise (0 = OFF; Walk-In QR & ChahPass always 0)', strftime('%s','now') * 1000),
  ('referral_min_order_paise', '10000', 'Minimum first SERVED order value in paise (Rs 100) to qualify for referral reward', strftime('%s','now') * 1000),
  ('referral_window_days', '30', 'Days from new user signup during which referral code can be applied and first Rs 100+ order completed', strftime('%s','now') * 1000),
  ('vendor_referral_cashback_bps', '500', 'Vendor referral cashback in bps (500 = 5%) on referred user first Rs 100+ order at their tapri', strftime('%s','now') * 1000),
  ('vendor_referral_max_cashback_paise', '2500', 'Maximum vendor referral cashback in paise (Rs 25)', strftime('%s','now') * 1000),
  ('customer_referral_coins_bps', '500', 'Customer referral ChahCoins reward in bps (500 = 5% of order value)', strftime('%s','now') * 1000),
  ('customer_referral_max_coins', '20', 'Maximum ChahCoins awarded to referring customer per qualifying referral (20 coins = Rs 20)', strftime('%s','now') * 1000),
  ('kulhad_monthly_orders_target', '500', 'Verified SERVED monthly orders required to unlock 500 Free Branded Kulhad Cups', strftime('%s','now') * 1000),
  ('kulhad_monthly_high_value_orders_target', '100', 'Minimum monthly SERVED orders >= Rs 100 required alongside 500 orders for Free Branded Kulhad Cups', strftime('%s','now') * 1000),
  ('kulhad_high_value_min_paise', '10000', 'Order gross threshold in paise (Rs 100) for high-value Kulhad Cup milestone tracking', strftime('%s','now') * 1000);

-- 6. High-Impact Composite Covering D1 Indexes (Slashes D1 Row Reads & Latency)
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_referral_code ON users(referral_code) WHERE referral_code IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_users_referred_by ON users(referred_by_user_id) WHERE referred_by_user_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_referral_rewards_referrer ON referral_rewards(referrer_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_vendor_status_date_gross ON orders(vendor_id, status, settlement_date, gross_paise);
CREATE INDEX IF NOT EXISTS idx_orders_customer_token_code ON orders(customer_id, token_code);
CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON order_items(order_id);
CREATE INDEX IF NOT EXISTS idx_vendor_ledger_vendor_status_date ON vendor_settlement_ledger(vendor_id, settlement_status, settlement_date);
CREATE INDEX IF NOT EXISTS idx_pending_rzp_provider_ref ON pending_razorpay_checkouts(provider_order_ref) WHERE provider_order_ref IS NOT NULL;
