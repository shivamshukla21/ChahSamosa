# ChahSamosa — 100% Cloudflare Free-Tier Backend

Serverless edge backend built with **Cloudflare Workers + Hono TypeScript + D1 (SQLite) + Workers KV + Hibernatable Durable Objects + Workers AI + Cron Triggers**.

## Quick Deploy Steps (5 Minutes, $0/month)

1. Install dependencies:
   ```bash
   cd cloudflare-backend
   npm install
   ```
2. Create D1 database and KV namespace, then paste the returned IDs into `wrangler.toml`:
   ```bash
   npx wrangler d1 create chahsamosa-db
   npx wrangler kv namespace create CACHE_KV
   ```
3. Apply SQL schema & control-plane seed migrations:
   ```bash
   npm run db:migrate:remote
   ```
4. Set required Cloudflare Worker Secrets (never placed in the Android APK):
   ```bash
   npx wrangler secret put JWT_SIGNING_SECRET
   npx wrangler secret put RAZORPAY_KEY_ID
   npx wrangler secret put RAZORPAY_KEY_SECRET
   npx wrangler secret put RAZORPAY_WEBHOOK_SECRET
   npx wrangler secret put RESEND_API_KEY
   npx wrangler secret put RESEND_FROM_EMAIL
   ```
5. Deploy to Cloudflare Edge (Indian POPs: Mumbai, Delhi, Bengaluru, Hyderabad, Chennai):
   ```bash
   npm run deploy
   ```
6. Copy your deployed Worker URL (e.g. `https://chahsamosa-api.<subdomain>.workers.dev/`) into **AI Studio → Settings → Secrets** as `CHAH_API_BASE_URL` (and your public `RAZORPAY_KEY_ID`), then rebuild the Android app.
