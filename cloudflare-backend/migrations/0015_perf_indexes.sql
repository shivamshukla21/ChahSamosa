-- Migration 0015: Hot-Path Covering Indexes for Lower D1 Row Reads & Faster Queries

CREATE INDEX IF NOT EXISTS idx_orders_razorpay_order_id
  ON orders (razorpay_order_id) WHERE razorpay_order_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_orders_razorpay_payment_id
  ON orders (razorpay_payment_id) WHERE razorpay_payment_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_vendor_ledger_order_id
  ON vendor_settlement_ledger (order_id) WHERE order_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_menu_items_vendor_today
  ON menu_items (vendor_id, is_available, is_available_today);

CREATE INDEX IF NOT EXISTS idx_vendors_zone_open_hygiene
  ON vendors (zone_id, is_open, hygiene_score DESC);

CREATE INDEX IF NOT EXISTS idx_fresh_batch_vendor_expiry
  ON fresh_batch_alerts (vendor_id, expires_at DESC);
