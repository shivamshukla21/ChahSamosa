#!/usr/bin/env bash
set -euo pipefail

echo "=== ChahSamosa Cloudflare Free-Tier Setup (Worker + D1 + KV + DO + AI) ==="

if ! command -v node >/dev/null 2>&1; then
  echo "Error: Node.js (v18+) is required. Install from https://nodejs.org/"
  exit 1
fi

echo "1/6 Installing dependencies..."
npm install

echo "2/6 Logging in to your Cloudflare account..."
npx wrangler login

echo "3/6 Creating Cloudflare D1 database (chahsamosa-db)..."
D1_OUT=$(npx wrangler d1 create chahsamosa-db 2>&1 || true)
echo "$D1_OUT"
D1_ID=$(echo "$D1_OUT" | grep -Eo '[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}' | head -n 1 || true)

if [ -z "${D1_ID}" ]; then
  read -rp "Paste your D1 database_id from Cloudflare Dashboard/CLI: " D1_ID
fi

echo "4/6 Creating Cloudflare Workers KV namespace (CACHE_KV)..."
KV_OUT=$(npx wrangler kv namespace create CACHE_KV 2>&1 || true)
echo "$KV_OUT"
KV_ID=$(echo "$KV_OUT" | grep -Eo '"id": *"[0-9a-f]{32}"' | grep -Eo '[0-9a-f]{32}' | head -n 1 || true)

if [ -z "${KV_ID}" ]; then
  read -rp "Paste your KV namespace id from Cloudflare Dashboard/CLI: " KV_ID
fi

echo "Updating wrangler.toml with D1 ID ($D1_ID) and KV ID ($KV_ID)..."
if [[ "$OSTYPE" == "darwin"* ]]; then
  sed -i '' "s/REPLACE_WITH_YOUR_D1_DATABASE_ID/$D1_ID/g" wrangler.toml
  sed -i '' "s/REPLACE_WITH_YOUR_KV_NAMESPACE_ID/$KV_ID/g" wrangler.toml
else
  sed -i "s/REPLACE_WITH_YOUR_D1_DATABASE_ID/$D1_ID/g" wrangler.toml
  sed -i "s/REPLACE_WITH_YOUR_KV_NAMESPACE_ID/$KV_ID/g" wrangler.toml
fi

echo "5/6 Applying D1 SQL schema & seed migrations..."
npx wrangler d1 migrations apply chahsamosa-db --remote

echo "Setting JWT_SIGNING_SECRET automatically..."
JWT_SECRET=$(node -e "console.log(require('crypto').randomBytes(48).toString('hex'))")
printf "%s" "$JWT_SECRET" | npx wrangler secret put JWT_SIGNING_SECRET

echo "6/6 Deploying ChahSamosa Worker to Cloudflare Edge..."
npx wrangler deploy

echo ""
echo "=== Done! ==="
echo "Next steps:"
echo "1. Copy the deployed https://chahsamosa-api.<your-subdomain>.workers.dev/ URL printed above."
echo "2. Open AI Studio -> Settings -> Secrets and set CHAH_API_BASE_URL to that URL (ending with /)."
echo "3. Optional: run 'npx wrangler secret put RAZORPAY_KEY_ID', 'RAZORPAY_KEY_SECRET', 'RAZORPAY_WEBHOOK_SECRET', and 'RESEND_API_KEY' when ready for live UPI/email."
