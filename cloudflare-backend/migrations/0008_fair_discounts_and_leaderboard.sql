-- ChahSamosa Migration 0008:
-- 1. Profit-protected Discount & ChahCoins Rules:
--    - ChahPass Active: 5% instant discount (cap ₹15/order, min ₹25) + 10 bonus ChahCoins on activation
--    - Non-ChahPass: 0% instant discount by default (Ops editable 0–100 bps = 0%–1%) + ChahCoins for future use
--    - ChahCoins: 1 ChahCoin = ₹0.50 (50 paise), earn 1% (100 bps -> ₹50 = 1 coin), redeem up to 20% of LEFT coin balance
-- 2. Clean up retired cash-wallet rules so Ops Rules screen only shows live rules
-- 3. Backfill fair ChahSamrat (Customer) & Golden Kulhad (Vendor) monthly leaderboard scores from real non-cancelled orders

DELETE FROM platform_rules WHERE rule_key IN (
  'instant_cashback_wallet_bps',
  'instant_cashback_razorpay_bps',
  'vendor_wallet_referral_bonus_paise',
  'chahpass_per_order_discount_paise'
);

INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('chahpass_monthly_price_paise', '9900', 'ChahPass 30-day membership price in paise (₹99)', strftime('%s','now') * 1000),
  ('chahpass_discount_bps', '500', 'ChahPass instant discount bps on orders >= ₹25 (500 = 5.0%, e.g. ₹2.50 on ₹50)', strftime('%s','now') * 1000),
  ('chahpass_max_discount_paise', '1500', 'Max ChahPass instant discount per order in paise (₹15 cap)', strftime('%s','now') * 1000),
  ('chahpass_bonus_coins', '10', 'Bonus ChahCoins credited on ₹99 ChahPass activation (10 coins = ₹5 value)', strftime('%s','now') * 1000),
  ('non_pass_instant_discount_bps', '0', 'Non-ChahPass instant discount bps (0 = 0%, max recommended 100 = 1%)', strftime('%s','now') * 1000),
  ('chahcoin_value_paise', '50', 'Rupee value of 1 ChahCoin in paise (50 = ₹0.50 per coin)', strftime('%s','now') * 1000),
  ('chahcoins_reward_bps', '100', 'ChahCoins earning rate in bps (100 = 1.0%: ₹50 order earns 1 coin worth ₹0.50)', strftime('%s','now') * 1000),
  ('chahcoins_redeem_balance_pct', '20', 'Max percentage of remaining ChahCoins balance redeemable per order (20%)', strftime('%s','now') * 1000),
  ('chahcoins_redeem_max_order_pct', '15', 'Safety cap: max percentage of post-discount payable coverable by ChahCoins (15%)', strftime('%s','now') * 1000),
  ('min_order_paise_for_points', '2500', 'Minimum ₹25 order to earn ChahCoins (ChahSamrat pts earned on all paid orders)', strftime('%s','now') * 1000),
  ('promo_banners_json', '[{"id":"bnr_pass","title":"ChahPass ₹99/mo: 5% Instant Off + ChahCoins","subtitle":"Skip the line with 0%-fee Direct UPI & Digital Pickup Token","badge":"CHAHPASS"},{"id":"bnr_combo","title":"Hot Kadhai Combos at Nearby Delhi NCR Tapris","subtitle":"Earn ChahCoins on every order & redeem up to 20% of balance","badge":"HOT COMBO"}]', 'Server-driven home banners', strftime('%s','now') * 1000);

UPDATE trigger_service_pipeline
SET config_json = '{"validityDays":30,"bonusCoins":10}'
WHERE id = 'stp_pass_2';

-- Fairly recalculate current monthly customer scores from actual non-cancelled paid orders (5 pts per ₹10, min 2 pts/order)
UPDATE monthly_customer_scores
SET
  verified_orders = COALESCE((
    SELECT COUNT(*)
    FROM orders o
    WHERE o.customer_id = monthly_customer_scores.user_id
      AND o.zone_id = monthly_customer_scores.zone_id
      AND o.status != 'CANCELLED'
      AND o.payment_status = 'PAID'
      AND substr(o.settlement_date, 1, 7) = monthly_customer_scores.month_key
  ), verified_orders),
  points = COALESCE((
    SELECT SUM(MAX(2, CAST(o.gross_paise / 1000 AS INTEGER) * 5))
    FROM orders o
    WHERE o.customer_id = monthly_customer_scores.user_id
      AND o.zone_id = monthly_customer_scores.zone_id
      AND o.status != 'CANCELLED'
      AND o.payment_status = 'PAID'
      AND substr(o.settlement_date, 1, 7) = monthly_customer_scores.month_key
  ), points);

-- Fairly recalculate current monthly vendor scores (10 base + hygiene/20 + rating per verified order, instead of 120+100=220)
UPDATE monthly_vendor_scores
SET
  verified_orders = COALESCE((
    SELECT COUNT(*)
    FROM orders o
    WHERE o.vendor_id = monthly_vendor_scores.vendor_id
      AND o.zone_id = monthly_vendor_scores.zone_id
      AND o.status != 'CANCELLED'
      AND o.payment_status = 'PAID'
      AND substr(o.settlement_date, 1, 7) = monthly_vendor_scores.month_key
  ), verified_orders),
  hygiene_score = COALESCE((SELECT v.hygiene_score FROM vendors v WHERE v.id = monthly_vendor_scores.vendor_id), hygiene_score),
  score = COALESCE((
    SELECT COUNT(*) * (10 + ROUND(COALESCE(v.hygiene_score, 90) / 20.0) + ROUND(COALESCE(v.rating, 4.5)))
    FROM orders o
    JOIN vendors v ON v.id = o.vendor_id
    WHERE o.vendor_id = monthly_vendor_scores.vendor_id
      AND o.zone_id = monthly_vendor_scores.zone_id
      AND o.status != 'CANCELLED'
      AND o.payment_status = 'PAID'
      AND substr(o.settlement_date, 1, 7) = monthly_vendor_scores.month_key
  ), score);
