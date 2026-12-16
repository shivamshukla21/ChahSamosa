-- V4.1: Add editable 1-year referral code validity rule & reset stale false-positive low bypass scores
INSERT OR IGNORE INTO platform_rules (rule_key, rule_value_json, description, updated_at)
VALUES (
  'referral_code_validity_days',
  '365',
  'How many days a customer/vendor referral code (RFUSR/RFVND) stays valid to invite others (365 = 1 year)',
  strftime('%s','now') * 1000
);

UPDATE vendors
SET bypass_risk_score = 0, bypass_flag_status = 'CLEAN'
WHERE bypass_flag_status = 'CLEAN' AND bypass_risk_score > 0 AND bypass_risk_score < 40;
