-- Migration 0011: Update Non-ChahPass instant discount to 1% (capped up to Rs. 10)
-- Keep ChahPass at 3% (capped at Rs. 10) for balanced repeat margins.

INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
  ('non_pass_instant_discount_bps', '100', 'Non-ChahPass instant discount in bps (100 = 1.0%) on orders >= Rs. 25 (Rs. 25-49 & >= Rs. 75)', strftime('%s','now') * 1000),
  ('non_pass_instant_max_paise', '1000', 'Hard max instant discount cap for Non-ChahPass orders (1000 = Rs. 10.00)', strftime('%s','now') * 1000);
