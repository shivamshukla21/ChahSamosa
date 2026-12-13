-- ChahSamosa Migration 0004:
-- 1. Role-scoped unique phone/email + dual verification flags (email_verified, phone_verified)
-- 2. Phase 1 Delhi NCR 5-Zone Geography (Delhi, Gurugram, Noida, Greater Noida, Ghaziabad)
-- 3. Deduplicated Pincode Micro-Divisions table + Vendor pincode/locality/kyc_status columns
-- 4. Automated PAN + Aadhaar OTP Vendor e-KYC table (UIDAI compliant: zero raw 12-digit Aadhaar storage)

-- Cloudflare D1 runs every migration inside an implicit transaction, where PRAGMA foreign_keys = OFF is ignored.
-- PRAGMA defer_foreign_keys = ON defers FK checks until transaction commit so users can be safely rebuilt.
PRAGMA defer_foreign_keys = ON;

-- Preserve child tables with ON DELETE CASCADE before dropping users
CREATE TABLE _tmp_wallets_0004 AS SELECT * FROM wallets;
CREATE TABLE _tmp_wallet_ledger_0004 AS SELECT * FROM wallet_ledger_entries;

-- Rebuild users table so mobile/email are unique PER ROLE (Vendor can also create a Customer account with same mobile)
-- and nullable during frictionless signup before dual verification completes.
CREATE TABLE users_v2 (
  id TEXT PRIMARY KEY,
  full_name TEXT NOT NULL,
  primary_role TEXT NOT NULL DEFAULT 'CUSTOMER',
  phone TEXT,
  phone_hash TEXT,
  email TEXT,
  password_hash TEXT NOT NULL,
  roles_json TEXT NOT NULL DEFAULT '["CUSTOMER"]',
  email_verified INTEGER NOT NULL DEFAULT 0,
  phone_verified INTEGER NOT NULL DEFAULT 0,
  home_zone_id TEXT DEFAULT 'zone_delhi',
  corporate_org_id TEXT,
  referred_by_vendor_id TEXT,
  referral_bonus_paid INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  UNIQUE(primary_role, phone),
  UNIQUE(primary_role, email)
);

INSERT INTO users_v2 (
  id, full_name, primary_role, phone, phone_hash, email, password_hash, roles_json,
  email_verified, phone_verified, home_zone_id, corporate_org_id,
  referred_by_vendor_id, referral_bonus_paid, created_at, updated_at
)
SELECT
  id,
  full_name,
  CASE
    WHEN roles_json LIKE '%OPS_ADMIN%' THEN 'OPS_ADMIN'
    WHEN roles_json LIKE '%VENDOR%' THEN 'VENDOR'
    ELSE 'CUSTOMER'
  END AS primary_role,
  CASE WHEN phone LIKE 'g_%' THEN NULL ELSE phone END AS phone,
  CASE WHEN phone LIKE 'g_%' THEN NULL ELSE phone_hash END AS phone_hash,
  email,
  password_hash,
  roles_json,
  CASE WHEN email IS NOT NULL AND email != '' THEN 1 ELSE 0 END AS email_verified,
  CASE
    WHEN id LIKE 'usr_seed_%' THEN 1
    WHEN phone LIKE 'g_%' THEN 0
    ELSE 0
  END AS phone_verified,
  'zone_delhi' AS home_zone_id,
  corporate_org_id,
  referred_by_vendor_id,
  referral_bonus_paid,
  created_at,
  updated_at
FROM users;

DROP TABLE users;
ALTER TABLE users_v2 RENAME TO users;

-- Restore child rows if DROP TABLE users triggered ON DELETE CASCADE
INSERT OR IGNORE INTO wallets SELECT * FROM _tmp_wallets_0004;
INSERT OR IGNORE INTO wallet_ledger_entries SELECT * FROM _tmp_wallet_ledger_0004;
DROP TABLE _tmp_wallets_0004;
DROP TABLE _tmp_wallet_ledger_0004;

CREATE INDEX IF NOT EXISTS idx_users_role_phone ON users (primary_role, phone);
CREATE INDEX IF NOT EXISTS idx_users_role_email ON users (primary_role, email);

-- Phase 1 Delhi NCR 5-Zone Geography (deactivate non-NCR zones safely without breaking FKs)
UPDATE micro_zones SET is_serviceable = 0;

INSERT INTO micro_zones (id, name, city, center_lat, center_lng, radius_meters, is_serviceable, tagline)
VALUES
  ('zone_delhi', 'Delhi', 'Delhi NCR', 28.6139, 77.2090, 22000, 1, 'Connaught Place, South Delhi, Rohini, Dwarka & Campus Tapris'),
  ('zone_gurugram', 'Gurugram', 'Delhi NCR', 28.4595, 77.0266, 18000, 1, 'CyberHub, Udyog Vihar, Golf Course Rd & Sector Tapris'),
  ('zone_noida', 'Noida', 'Delhi NCR', 28.5355, 77.3910, 16000, 1, 'Sector 62, Sector 18, Sector 125 & Express Tapris'),
  ('zone_greater_noida', 'Greater Noida', 'Delhi NCR', 28.4744, 77.5040, 18000, 1, 'Knowledge Park, Pari Chowk, Alpha & Gamma Tapris'),
  ('zone_ghaziabad', 'Ghaziabad', 'Delhi NCR', 28.6692, 77.4538, 16000, 1, 'Indirapuram, Vaishali, Kaushambi & Raj Nagar Tapris')
ON CONFLICT(id) DO UPDATE SET
  name = excluded.name,
  city = excluded.city,
  center_lat = excluded.center_lat,
  center_lng = excluded.center_lng,
  radius_meters = excluded.radius_meters,
  is_serviceable = 1,
  tagline = excluded.tagline;

-- Deduplicated Pincode Micro-Divisions (multiple tapris in same pincode link to 1 row)
CREATE TABLE IF NOT EXISTS pincode_micro_divisions (
  pincode TEXT PRIMARY KEY,
  zone_id TEXT NOT NULL,
  locality_name TEXT NOT NULL,
  district TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  FOREIGN KEY (zone_id) REFERENCES micro_zones(id)
);

CREATE INDEX IF NOT EXISTS idx_pincode_zone ON pincode_micro_divisions (zone_id, pincode);

-- Extend vendors with pincode, locality_name, and automated e-KYC status
ALTER TABLE vendors ADD COLUMN pincode TEXT NOT NULL DEFAULT '';
ALTER TABLE vendors ADD COLUMN locality_name TEXT NOT NULL DEFAULT '';
ALTER TABLE vendors ADD COLUMN kyc_status TEXT NOT NULL DEFAULT 'NOT_SUBMITTED';

CREATE INDEX IF NOT EXISTS idx_vendors_zone_pincode_open
  ON vendors (zone_id, pincode, is_open);

-- Automated PAN + Aadhaar OTP Vendor e-KYC table (UIDAI compliant: NO raw 12-digit Aadhaar)
CREATE TABLE IF NOT EXISTS vendor_kyc (
  vendor_id TEXT PRIMARY KEY,
  owner_user_id TEXT NOT NULL,
  legal_name TEXT NOT NULL DEFAULT '',
  pan_masked TEXT,
  pan_hash TEXT,
  pan_verified INTEGER NOT NULL DEFAULT 0,
  pan_holder_name TEXT,
  aadhaar_masked TEXT,
  aadhaar_ref_id TEXT,
  aadhaar_verified INTEGER NOT NULL DEFAULT 0,
  bank_account_last4 TEXT,
  bank_ifsc TEXT,
  payout_vpa TEXT,
  fssai_number TEXT,
  kyc_status TEXT NOT NULL DEFAULT 'NOT_SUBMITTED',
  verified_at INTEGER,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY (vendor_id) REFERENCES vendors(id) ON DELETE CASCADE,
  FOREIGN KEY (owner_user_id) REFERENCES users(id)
);

CREATE INDEX IF NOT EXISTS idx_vendor_kyc_status ON vendor_kyc (kyc_status);

PRAGMA defer_foreign_keys = OFF;
