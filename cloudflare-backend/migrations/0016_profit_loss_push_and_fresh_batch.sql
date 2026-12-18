-- Migration 0016: Unit Economics (Per-Order Profit/Loss Ledger), Stock-Race Auto-Cancel Reason,
-- 1-Tap Fresh Batch Close Toggle, and Background FCM Push Notification Tokens

ALTER TABLE orders ADD COLUMN customer_paid_paise INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN instant_promo_paise INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN chahcoins_discount_paise INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN referral_cost_paise INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN cancel_reason TEXT;

UPDATE orders
SET customer_paid_paise = MAX(0, gross_paise - instant_discount_paise),
    chahcoins_discount_paise = CASE
      WHEN chahcoins_redeemed > 0 THEN MIN(instant_discount_paise, chahcoins_redeemed * 100)
      ELSE 0
    END,
    instant_promo_paise = MAX(
      0,
      instant_discount_paise - CASE WHEN chahcoins_redeemed > 0 THEN MIN(instant_discount_paise, chahcoins_redeemed * 100) ELSE 0 END
    )
WHERE gross_paise > 0 AND customer_paid_paise = 0;

ALTER TABLE fresh_batch_alerts ADD COLUMN is_active INTEGER NOT NULL DEFAULT 1;

CREATE TABLE IF NOT EXISTS device_push_tokens (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  role TEXT NOT NULL,
  fcm_token TEXT NOT NULL,
  platform TEXT NOT NULL DEFAULT 'ANDROID',
  updated_at INTEGER NOT NULL,
  UNIQUE(user_id, fcm_token)
);

CREATE INDEX IF NOT EXISTS idx_device_push_tokens_user_role
  ON device_push_tokens(user_id, role);

CREATE INDEX IF NOT EXISTS idx_orders_settlement_date
  ON orders(settlement_date, status, created_at);
