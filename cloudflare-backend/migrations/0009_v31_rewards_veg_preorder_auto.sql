-- Migration 0009: V3.1 Rewards (1 ChahCoin = ₹1 on >= ₹50 + 50p instant), Pure Veg, Pre-Order Control, Auto Stock, Freshness Ratings & Pickup Slots

ALTER TABLE vendors ADD COLUMN is_pure_veg INTEGER;
ALTER TABLE vendors ADD COLUMN accepts_preorders INTEGER NOT NULL DEFAULT 1;
ALTER TABLE vendors ADD COLUMN avg_freshness_score REAL NOT NULL DEFAULT 85.0;

ALTER TABLE menu_items ADD COLUMN is_auto_stock INTEGER NOT NULL DEFAULT 0;

ALTER TABLE orders ADD COLUMN pickup_slot_minutes INTEGER NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN freshness_rating INTEGER;

ALTER TABLE order_ratings ADD COLUMN freshness_score INTEGER NOT NULL DEFAULT 85;

-- Update live dynamic pricing & monthly ChahSamrat reward rules (1 ChahCoin = ₹1.00)
INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('chahcoin_value_paise', '100', 'Rupee value of 1 ChahCoin in paise (100 = ₹1.00 per coin)', strftime('%s','now') * 1000),
  ('chahcoin_min_order_paise', '5000', 'Minimum order subtotal in paise to earn 1 ChahCoin (5000 = ₹50.00)', strftime('%s','now') * 1000),
  ('non_pass_instant_discount_bps', '100', 'Non-ChahPass instant discount bps on orders >= ₹25 (100 = 1.0%, capped by non_pass_instant_max_paise)', strftime('%s','now') * 1000),
  ('non_pass_instant_max_paise', '50', 'Max instant discount in paise for Non-ChahPass orders (50 = ₹0.50)', strftime('%s','now') * 1000),
  ('non_pass_combo_min_paise', '7500', 'Min order subtotal in paise where Non-ChahPass gets BOTH 50p instant AND ChahCoins (7500 = ₹75)', strftime('%s','now') * 1000),
  ('chahpass_bonus_coins', '5', 'Bonus ChahCoins credited on ₹99 ChahPass activation (5 coins = ₹5.00 value)', strftime('%s','now') * 1000),
  ('chahcoins_redeem_balance_pct', '20', 'Max percentage of remaining ChahCoins balance redeemable per order (20%, min 1 coin if balance >= 1)', strftime('%s','now') * 1000),
  ('chahcoins_redeem_max_order_pct', '15', 'Safety cap: max percentage of post-discount payable coverable by ChahCoins (15%)', strftime('%s','now') * 1000),
  ('monthly_chahsamrat_top1_coins', '50', 'Month-end ChahCoins prize for Rank 1 ChahSamrat customer', strftime('%s','now') * 1000),
  ('monthly_chahsamrat_top2_coins', '30', 'Month-end ChahCoins prize for Rank 2 ChahSamrat customer', strftime('%s','now') * 1000),
  ('monthly_chahsamrat_top3_coins', '20', 'Month-end ChahCoins prize for Rank 3 ChahSamrat customer', strftime('%s','now') * 1000),
  ('monthly_chahsamrat_top10_coins', '10', 'Month-end ChahCoins prize for Ranks 4-10 ChahSamrat customers', strftime('%s','now') * 1000);

UPDATE trigger_service_pipeline
SET config_json = '{"durationDays":30,"bonusCoins":5}'
WHERE id = 'stp_pass_2';
