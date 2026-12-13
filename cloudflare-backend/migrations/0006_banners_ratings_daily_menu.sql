-- ChahSamosa Migration 0006:
-- 1. Vendor Food Banners (compressed JPEG/WebP served via cacheable Worker endpoint) + rating_count
-- 2. Daily Master Menu (default_daily_qty + is_available_today toggle without losing saved catalog)
-- 3. Order frozen pickup GPS snapshot + Verified Post-Serve Food (/5) & Hygiene (/100) Ratings

ALTER TABLE vendors ADD COLUMN banner_updated_at INTEGER NOT NULL DEFAULT 0;
ALTER TABLE vendors ADD COLUMN rating_count INTEGER NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS vendor_banners (
  vendor_id TEXT PRIMARY KEY,
  mime_type TEXT NOT NULL,
  image_base64 TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);

ALTER TABLE menu_items ADD COLUMN default_daily_qty INTEGER NOT NULL DEFAULT 25;
ALTER TABLE menu_items ADD COLUMN is_available_today INTEGER NOT NULL DEFAULT 1;

ALTER TABLE orders ADD COLUMN pickup_lat REAL NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN pickup_lng REAL NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN pickup_address TEXT NOT NULL DEFAULT '';
ALTER TABLE orders ADD COLUMN food_rating INTEGER;
ALTER TABLE orders ADD COLUMN hygiene_rating INTEGER;
ALTER TABLE orders ADD COLUMN rated_at INTEGER;

CREATE TABLE IF NOT EXISTS order_ratings (
  id TEXT PRIMARY KEY,
  order_id TEXT NOT NULL UNIQUE,
  vendor_id TEXT NOT NULL,
  customer_id TEXT NOT NULL,
  food_rating INTEGER NOT NULL,
  hygiene_score INTEGER NOT NULL,
  review_note TEXT,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_order_ratings_vendor ON order_ratings(vendor_id, created_at DESC);
