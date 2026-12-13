-- ChahSamosa Migration 0003: Real Email/Phone OTP Verifications

CREATE TABLE IF NOT EXISTS otp_verifications (
  id TEXT PRIMARY KEY,
  target TEXT NOT NULL,          -- normalized email or 10-digit Indian mobile
  channel TEXT NOT NULL,         -- EMAIL or PHONE
  otp_hash TEXT NOT NULL,        -- SHA-256 hash of 6-digit CSPRNG OTP
  attempts INTEGER NOT NULL DEFAULT 0,
  is_verified INTEGER NOT NULL DEFAULT 0,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_otp_target_created
  ON otp_verifications (target, created_at DESC);
