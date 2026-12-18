-- 0017_vendor_prep_notes_and_batch_push.sql
-- Adds vendor prep ETA & customer-visible order notes + zone-scoped FCM push tokens

ALTER TABLE orders ADD COLUMN vendor_prep_minutes INTEGER;
ALTER TABLE orders ADD COLUMN vendor_note TEXT;

ALTER TABLE device_push_tokens ADD COLUMN zone_id TEXT;
CREATE INDEX IF NOT EXISTS idx_device_push_tokens_zone_role ON device_push_tokens(zone_id, role);
