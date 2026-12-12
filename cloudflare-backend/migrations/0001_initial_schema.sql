-- ChahSamosa Cloudflare D1 Relational Schema (v1)
-- All monetary amounts stored strictly as INTEGER paise (₹1.00 = 100 paise)

PRAGMA foreign_keys = ON;

-- 1. Identity & Multi-Device Session Rotation
CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  full_name TEXT NOT NULL,
  phone TEXT NOT NULL UNIQUE,
  phone_hash TEXT NOT NULL UNIQUE,
  email TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  roles_json TEXT NOT NULL DEFAULT '["CUSTOMER"]',
  home_zone_id TEXT,
  corporate_org_id TEXT,
  referred_by_vendor_id TEXT,
  referral_bonus_paid INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS user_sessions (
  session_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  token_family_id TEXT NOT NULL,
  refresh_token_hash TEXT NOT NULL UNIQUE,
  previous_token_hash TEXT,
  device_name TEXT NOT NULL,
  user_agent TEXT NOT NULL,
  ip_address TEXT NOT NULL,
  is_revoked INTEGER NOT NULL DEFAULT 0,
  revoked_reason TEXT,
  expires_at INTEGER NOT NULL,
  last_seen_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sessions_user_revoked
  ON user_sessions (user_id, is_revoked, last_seen_at DESC);
CREATE INDEX IF NOT EXISTS idx_sessions_family
  ON user_sessions (token_family_id);

-- 2. Hyperlocal Micro-Zones, Tapris, Menu & Anti-Bypass Telemetry
CREATE TABLE IF NOT EXISTS micro_zones (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  city TEXT NOT NULL,
  center_lat REAL NOT NULL,
  center_lng REAL NOT NULL,
  radius_meters INTEGER NOT NULL DEFAULT 2500,
  is_serviceable INTEGER NOT NULL DEFAULT 1,
  tagline TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS vendors (
  id TEXT PRIMARY KEY,
  owner_user_id TEXT NOT NULL,
  zone_id TEXT NOT NULL,
  name TEXT NOT NULL,
  specialty TEXT NOT NULL,
  address TEXT NOT NULL,
  lat REAL NOT NULL,
  lng REAL NOT NULL,
  is_open INTEGER NOT NULL DEFAULT 1,
  rating REAL NOT NULL DEFAULT 4.5,
  hygiene_score INTEGER NOT NULL DEFAULT 92,
  tapri_pro_tier TEXT NOT NULL DEFAULT 'STANDARD',
  sponsored_until INTEGER NOT NULL DEFAULT 0,
  payout_vpa TEXT NOT NULL,
  owner_phone_hash TEXT NOT NULL,
  daily_order_count INTEGER NOT NULL DEFAULT 0,
  daily_count_date TEXT NOT NULL DEFAULT '',
  zero_commission_until INTEGER NOT NULL DEFAULT 0,
  free_cup_credits INTEGER NOT NULL DEFAULT 0,
  monthly_cup_milestone_target INTEGER NOT NULL DEFAULT 250,
  bypass_risk_score INTEGER NOT NULL DEFAULT 0,
  bypass_flag_status TEXT NOT NULL DEFAULT 'CLEAN',
  created_at INTEGER NOT NULL,
  FOREIGN KEY (owner_user_id) REFERENCES users(id),
  FOREIGN KEY (zone_id) REFERENCES micro_zones(id)
);

CREATE INDEX IF NOT EXISTS idx_vendors_zone_open_rating
  ON vendors (zone_id, is_open, rating DESC);
CREATE INDEX IF NOT EXISTS idx_vendors_owner
  ON vendors (owner_user_id);

CREATE TABLE IF NOT EXISTS menu_items (
  id TEXT PRIMARY KEY,
  vendor_id TEXT NOT NULL,
  name TEXT NOT NULL,
  category TEXT NOT NULL,
  description TEXT NOT NULL,
  price_paise INTEGER NOT NULL,
  stock_qty INTEGER NOT NULL DEFAULT 0,
  is_combo INTEGER NOT NULL DEFAULT 0,
  combo_savings_paise INTEGER NOT NULL DEFAULT 0,
  is_available INTEGER NOT NULL DEFAULT 1,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY (vendor_id) REFERENCES vendors(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_menu_vendor_avail
  ON menu_items (vendor_id, is_available, is_combo DESC);

CREATE TABLE IF NOT EXISTS fresh_batch_alerts (
  id TEXT PRIMARY KEY,
  vendor_id TEXT NOT NULL,
  zone_id TEXT NOT NULL,
  item_name TEXT NOT NULL,
  batch_qty INTEGER NOT NULL,
  message TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  FOREIGN KEY (vendor_id) REFERENCES vendors(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_fresh_batch_zone_expiry
  ON fresh_batch_alerts (zone_id, expires_at DESC);

CREATE TABLE IF NOT EXISTS vendor_engagement_events (
  id TEXT PRIMARY KEY,
  vendor_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  event_type TEXT NOT NULL, -- MENU_VIEW, QR_SCAN, PAID_ORDER
  distance_meters INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_engagement_vendor_time
  ON vendor_engagement_events (vendor_id, created_at DESC);

-- 3. Orders, Atomic Stock Locks & Financial Ledgers
CREATE TABLE IF NOT EXISTS stock_locks (
  id TEXT PRIMARY KEY,
  idempotency_key TEXT NOT NULL,
  menu_item_id TEXT NOT NULL,
  qty INTEGER NOT NULL,
  status TEXT NOT NULL DEFAULT 'LOCKED', -- LOCKED, COMMITTED, RELEASED
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_stock_locks_status_expiry
  ON stock_locks (status, expires_at);

CREATE TABLE IF NOT EXISTS orders (
  id TEXT PRIMARY KEY,
  idempotency_key TEXT NOT NULL UNIQUE,
  customer_id TEXT NOT NULL,
  vendor_id TEXT NOT NULL,
  zone_id TEXT NOT NULL,
  order_mode TEXT NOT NULL, -- WALKIN_QR, PREORDER
  token_code TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'NEW', -- NEW, FRYING, READY, SERVED, CANCELLED
  payment_method TEXT NOT NULL, -- CHAH_WALLET, RAZORPAY
  payment_status TEXT NOT NULL DEFAULT 'PAID',
  razorpay_order_id TEXT,
  razorpay_payment_id TEXT,
  customer_vpa TEXT,
  gross_paise INTEGER NOT NULL,
  instant_discount_paise INTEGER NOT NULL,
  chahcoins_earned INTEGER NOT NULL,
  commission_slab_bps INTEGER NOT NULL, -- e.g. 800 = 8%, 500 = 5%, 200 = 2%
  commission_paise INTEGER NOT NULL,
  gst_on_commission_paise INTEGER NOT NULL,
  reward_pool_paise INTEGER NOT NULL,
  gateway_fee_paise INTEGER NOT NULL,
  vendor_net_payable_paise INTEGER NOT NULL,
  platform_net_profit_paise INTEGER NOT NULL,
  receipt_emailed INTEGER NOT NULL DEFAULT 0,
  settlement_date TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY (customer_id) REFERENCES users(id),
  FOREIGN KEY (vendor_id) REFERENCES vendors(id)
);

CREATE INDEX IF NOT EXISTS idx_orders_vendor_status_created
  ON orders (vendor_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_customer_created
  ON orders (customer_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_customer_vendor_day
  ON orders (customer_id, vendor_id, settlement_date);

CREATE TABLE IF NOT EXISTS order_items (
  id TEXT PRIMARY KEY,
  order_id TEXT NOT NULL,
  menu_item_id TEXT NOT NULL,
  item_name TEXT NOT NULL,
  qty INTEGER NOT NULL,
  unit_price_paise INTEGER NOT NULL,
  line_total_paise INTEGER NOT NULL,
  FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS wallets (
  user_id TEXT PRIMARY KEY,
  balance_paise INTEGER NOT NULL DEFAULT 0,
  chahcoins_balance INTEGER NOT NULL DEFAULT 0,
  streak_count INTEGER NOT NULL DEFAULT 0,
  corporate_allowance_paise INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS wallet_ledger_entries (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  idempotency_key TEXT NOT NULL UNIQUE,
  entry_type TEXT NOT NULL, -- TOPUP, ORDER_DEBIT, INSTANT_CASHBACK, CORPORATE_CREDIT, REFUND
  delta_paise INTEGER NOT NULL,
  delta_chahcoins INTEGER NOT NULL DEFAULT 0,
  reference_id TEXT,
  description TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_wallet_ledger_user_created
  ON wallet_ledger_entries (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS vendor_settlement_ledger (
  id TEXT PRIMARY KEY,
  vendor_id TEXT NOT NULL,
  order_id TEXT,
  settlement_date TEXT NOT NULL,
  entry_type TEXT NOT NULL, -- ORDER_PAYABLE, REFERRAL_BONUS, REFUND_DEBIT, BOOST_FEE
  gross_paise INTEGER NOT NULL DEFAULT 0,
  commission_paise INTEGER NOT NULL DEFAULT 0,
  gst_paise INTEGER NOT NULL DEFAULT 0,
  net_delta_paise INTEGER NOT NULL,
  settlement_status TEXT NOT NULL DEFAULT 'PENDING', -- PENDING, BATCHED, SETTLED
  payout_batch_id TEXT,
  created_at INTEGER NOT NULL,
  FOREIGN KEY (vendor_id) REFERENCES vendors(id)
);

CREATE INDEX IF NOT EXISTS idx_vendor_ledger_settlement
  ON vendor_settlement_ledger (vendor_id, settlement_date, settlement_status);

CREATE TABLE IF NOT EXISTS vendor_payout_batches (
  batch_id TEXT PRIMARY KEY,
  idempotency_key TEXT NOT NULL UNIQUE,
  vendor_id TEXT NOT NULL,
  settlement_date TEXT NOT NULL,
  order_count INTEGER NOT NULL,
  total_gross_paise INTEGER NOT NULL,
  total_commission_paise INTEGER NOT NULL,
  total_gst_paise INTEGER NOT NULL,
  total_bonus_paise INTEGER NOT NULL DEFAULT 0,
  net_payout_paise INTEGER NOT NULL,
  payout_vpa TEXT NOT NULL,
  utr_number TEXT,
  status TEXT NOT NULL DEFAULT 'INITIATED', -- INITIATED, SETTLED, FAILED
  created_at INTEGER NOT NULL,
  settled_at INTEGER,
  FOREIGN KEY (vendor_id) REFERENCES vendors(id)
);

CREATE INDEX IF NOT EXISTS idx_payout_batches_vendor
  ON vendor_payout_batches (vendor_id, created_at DESC);

-- 4. Monthly Zone Leaderboards
CREATE TABLE IF NOT EXISTS monthly_customer_scores (
  month_key TEXT NOT NULL,
  zone_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  display_name TEXT NOT NULL,
  verified_orders INTEGER NOT NULL DEFAULT 0,
  streak_days INTEGER NOT NULL DEFAULT 0,
  points INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (month_key, zone_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_leaderboard_customer
  ON monthly_customer_scores (month_key, zone_id, points DESC);

CREATE TABLE IF NOT EXISTS monthly_vendor_scores (
  month_key TEXT NOT NULL,
  zone_id TEXT NOT NULL,
  vendor_id TEXT NOT NULL,
  vendor_name TEXT NOT NULL,
  verified_orders INTEGER NOT NULL DEFAULT 0,
  hygiene_score INTEGER NOT NULL DEFAULT 90,
  freshness_sla_pct INTEGER NOT NULL DEFAULT 96,
  score INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (month_key, zone_id, vendor_id)
);

CREATE INDEX IF NOT EXISTS idx_leaderboard_vendor
  ON monthly_vendor_scores (month_key, zone_id, score DESC);

-- 5. MNC-Inspired 4 Core DB-Driven Trigger & Service Pipeline Control Tables
CREATE TABLE IF NOT EXISTS triggers_master (
  trigger_code TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  description TEXT NOT NULL,
  is_active INTEGER NOT NULL DEFAULT 1,
  rollback_strategy TEXT NOT NULL DEFAULT 'SAGA_REVERSE'
);

CREATE TABLE IF NOT EXISTS services_registry (
  service_code TEXT PRIMARY KEY,
  handler_key TEXT NOT NULL,
  description TEXT NOT NULL,
  timeout_ms INTEGER NOT NULL DEFAULT 4000,
  max_retries INTEGER NOT NULL DEFAULT 1,
  is_critical INTEGER NOT NULL DEFAULT 1,
  supports_rollback INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS trigger_service_pipeline (
  id TEXT PRIMARY KEY,
  trigger_code TEXT NOT NULL,
  service_code TEXT NOT NULL,
  step_order INTEGER NOT NULL,
  is_enabled INTEGER NOT NULL DEFAULT 1,
  config_json TEXT NOT NULL DEFAULT '{}',
  FOREIGN KEY (trigger_code) REFERENCES triggers_master(trigger_code) ON DELETE CASCADE,
  FOREIGN KEY (service_code) REFERENCES services_registry(service_code) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pipeline_trigger_order
  ON trigger_service_pipeline (trigger_code, is_enabled, step_order ASC);

CREATE TABLE IF NOT EXISTS trigger_execution_logs (
  exec_id TEXT PRIMARY KEY,
  idempotency_key TEXT NOT NULL,
  trigger_code TEXT NOT NULL,
  user_id TEXT NOT NULL,
  status TEXT NOT NULL, -- SUCCESS, ROLLED_BACK, FAILED
  step_traces_json TEXT NOT NULL,
  total_ms INTEGER NOT NULL,
  error_message TEXT,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_exec_logs_created
  ON trigger_execution_logs (created_at DESC);

-- 6. Zero-Hardcoding Dynamic Platform Rules & Banners
CREATE TABLE IF NOT EXISTS platform_rules (
  rule_key TEXT PRIMARY KEY,
  rule_value_json TEXT NOT NULL,
  description TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);
