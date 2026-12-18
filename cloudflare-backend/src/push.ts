import type { Env } from './types';

interface FirebaseServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

export interface FcmPushPayload {
  title: string;
  body: string;
  channelId:
    | 'chah_vendor_orders'
    | 'chah_customer_ready'
    | 'chah_customer_updates'
    | 'chah_customer_updates_v2'
    | 'chah_fresh_batches';
  type:
    | 'NEW_ORDER'
    | 'ORDER_READY'
    | 'ORDER_STATUS'
    | 'ORDER_CANCELLED_REFUND'
    | 'FRESH_BATCH_ALERT'
    | 'TEST_PUSH';
  orderId?: string;
  tokenCode?: string;
  status?: string;
  vendorId?: string;
  amountPaise?: number;
  vendorPrepMinutes?: number | null;
  vendorNote?: string | null;
}

function base64UrlEncodeBytes(bytes: Uint8Array): string {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function base64UrlEncodeText(text: string): string {
  return base64UrlEncodeBytes(new TextEncoder().encode(text));
}

function pemToArrayBuffer(pem: string): ArrayBuffer {
  const clean = pem
    .replace(/\\n/g, '\n')
    .replace(/-----BEGIN PRIVATE KEY-----/g, '')
    .replace(/-----END PRIVATE KEY-----/g, '')
    .replace(/\s+/g, '');
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

function parseServiceAccount(env: Env): FirebaseServiceAccount | null {
  const raw = env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();
  if (!raw) {
    console.warn('[FCM] FIREBASE_SERVICE_ACCOUNT_JSON secret is empty or unset.');
    return null;
  }
  try {
    const parsed = JSON.parse(raw) as Partial<FirebaseServiceAccount>;
    if (!parsed.project_id || !parsed.client_email || !parsed.private_key) {
      console.error('[FCM] FIREBASE_SERVICE_ACCOUNT_JSON missing project_id/client_email/private_key.');
      return null;
    }
    return {
      project_id: parsed.project_id.trim(),
      client_email: parsed.client_email.trim(),
      private_key: parsed.private_key,
    };
  } catch (err) {
    console.error('[FCM] Failed to parse FIREBASE_SERVICE_ACCOUNT_JSON:', err);
    return null;
  }
}

export function isFirebasePushConfigured(env: Env): {
  configured: boolean;
  projectId: string | null;
  reason: string;
} {
  const raw = env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();
  if (!raw) {
    return {
      configured: false,
      projectId: null,
      reason: 'FIREBASE_SERVICE_ACCOUNT_JSON secret is not set on Cloudflare Worker.',
    };
  }
  const sa = parseServiceAccount(env);
  if (!sa) {
    return {
      configured: false,
      projectId: null,
      reason: 'FIREBASE_SERVICE_ACCOUNT_JSON is invalid JSON or missing project_id/client_email/private_key.',
    };
  }
  return { configured: true, projectId: sa.project_id, reason: 'OK' };
}

async function getFcmAccessToken(env: Env, sa: FirebaseServiceAccount): Promise<string | null> {
  const kvKey = `fcm_oauth_token:${sa.project_id}`;
  const cached = await env.CACHE_KV.get(kvKey).catch(() => null);
  if (cached) return cached;

  const nowSec = Math.floor(Date.now() / 1000);
  const header = base64UrlEncodeText(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const claim = base64UrlEncodeText(
    JSON.stringify({
      iss: sa.client_email,
      scope: 'https://www.googleapis.com/auth/firebase.messaging',
      aud: 'https://oauth2.googleapis.com/token',
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  );
  const signingInput = `${header}.${claim}`;

  const cryptoKey = await crypto.subtle.importKey(
    'pkcs8',
    pemToArrayBuffer(sa.private_key),
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const sigBuffer = await crypto.subtle.sign(
    'RSASSA-PKCS1-v1_5',
    cryptoKey,
    new TextEncoder().encode(signingInput),
  );
  const assertion = `${signingInput}.${base64UrlEncodeBytes(new Uint8Array(sigBuffer))}`;

  const tokenResp = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: `grant_type=${encodeURIComponent('urn:ietf:params:oauth:grant-type:jwt-bearer')}&assertion=${encodeURIComponent(assertion)}`,
  }).catch((err) => {
    console.error('[FCM] OAuth token fetch network error:', err);
    return null;
  });

  if (!tokenResp?.ok) {
    const errBody = tokenResp ? await tokenResp.text().catch(() => '') : '';
    console.error(`[FCM] OAuth token error status=${tokenResp?.status ?? 0} body=${errBody.slice(0, 300)}`);
    return null;
  }
  const tokenData = (await tokenResp.json().catch(() => ({}))) as { access_token?: string; expires_in?: number };
  const accessToken = tokenData.access_token?.trim();
  if (!accessToken) {
    console.error('[FCM] OAuth token response did not include access_token');
    return null;
  }

  const ttl = Math.max(300, Math.min(3300, Number(tokenData.expires_in ?? 3500) - 180));
  await env.CACHE_KV.put(kvKey, accessToken, { expirationTtl: ttl }).catch(() => null);
  return accessToken;
}

async function sendFcmBatchToTokens(
  env: Env,
  sa: FirebaseServiceAccount,
  tokens: string[],
  payload: FcmPushPayload,
): Promise<{ sent: number; failed: number; errorDetail?: string }> {
  const uniqueTokens = Array.from(new Set(tokens.map((t) => t.trim()).filter(Boolean)));
  if (uniqueTokens.length === 0) return { sent: 0, failed: 0 };

  const accessToken = await getFcmAccessToken(env, sa).catch((err) => {
    console.error('[FCM] getFcmAccessToken exception:', err);
    return null;
  });
  if (!accessToken) {
    return { sent: 0, failed: uniqueTokens.length, errorDetail: 'Failed to obtain Firebase OAuth access token' };
  }

  const endpoint = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/messages:send`;
  const dataMap: Record<string, string> = {
    title: payload.title,
    body: payload.body,
    channelId: payload.channelId,
    type: payload.type,
    orderId: payload.orderId ?? '',
    tokenCode: payload.tokenCode ?? '',
    status: payload.status ?? '',
    vendorId: payload.vendorId ?? '',
    amountPaise: String(payload.amountPaise ?? 0),
    vendorPrepMinutes: payload.vendorPrepMinutes ? String(payload.vendorPrepMinutes) : '',
    vendorNote: payload.vendorNote ?? '',
    sentAt: String(Date.now()),
  };

  let sent = 0;
  let failed = 0;
  let firstError: string | undefined;

  await Promise.all(
    uniqueTokens.map(async (fcmToken) => {
      const resp = await fetch(endpoint, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${accessToken}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          message: {
            token: fcmToken,
            data: dataMap,
            android: {
              priority: 'HIGH',
              ttl: '600s',
            },
          },
        }),
      }).catch((err) => {
        console.error('[FCM] messages:send network failure:', err);
        return null;
      });

      if (resp?.ok) {
        sent++;
        return;
      }

      failed++;
      const status = resp?.status ?? 0;
      const errText = resp ? await resp.text().catch(() => '') : 'Network error';
      if (!firstError) firstError = `FCM ${status}: ${errText.slice(0, 180)}`;
      console.error(`[FCM] messages:send failed status=${status} body=${errText.slice(0, 300)}`);

      if (status === 404 || status === 400) {
        if (errText.includes('UNREGISTERED') || errText.includes('INVALID_ARGUMENT') || errText.includes('Requested entity was not found')) {
          await env.DB.prepare(`DELETE FROM device_push_tokens WHERE fcm_token = ?`)
            .bind(fcmToken)
            .run()
            .catch(() => null);
        }
      }
    }),
  );

  return { sent, failed, errorDetail: firstError };
}

/**
 * Dispatches a HIGH-priority data-only FCM HTTP v1 message so Android delivers
 * background/screen-off notifications via ChahFirebaseMessagingService even when app is closed.
 */
export async function sendFcmPushToUser(
  env: Env,
  userId: string,
  roleFilter: 'CUSTOMER' | 'VENDOR' | 'ANY',
  payload: FcmPushPayload,
): Promise<{ sent: number; failed: number; tokenCount: number; errorDetail?: string }> {
  if (!userId) return { sent: 0, failed: 0, tokenCount: 0, errorDetail: 'Missing userId' };
  const sa = parseServiceAccount(env);
  if (!sa) return { sent: 0, failed: 0, tokenCount: 0, errorDetail: 'FCM not configured on Worker' };

  const tokensRes = roleFilter === 'ANY'
    ? await env.DB.prepare(`SELECT fcm_token FROM device_push_tokens WHERE user_id = ? LIMIT 8`)
        .bind(userId)
        .all<{ fcm_token: string }>()
        .catch((err) => {
          console.error('[FCM] DB query failed (ANY):', err);
          return { results: [] as Array<{ fcm_token: string }> };
        })
    : await env.DB.prepare(`SELECT fcm_token FROM device_push_tokens WHERE user_id = ? AND role = ? LIMIT 8`)
        .bind(userId, roleFilter)
        .all<{ fcm_token: string }>()
        .catch((err) => {
          console.error('[FCM] DB query failed (role):', err);
          return { results: [] as Array<{ fcm_token: string }> };
        });

  const tokens = (tokensRes.results ?? []).map((r) => r.fcm_token).filter(Boolean);
  if (tokens.length === 0) {
    console.warn(`[FCM] No registered device_push_tokens for user=${userId} role=${roleFilter}`);
    return { sent: 0, failed: 0, tokenCount: 0, errorDetail: `No registered tokens for role=${roleFilter}` };
  }

  const result = await sendFcmBatchToTokens(env, sa, tokens, payload);
  return { ...result, tokenCount: tokens.length };
}

/**
 * Broadcasts Fresh Batch alerts to all Customer devices in a zone (or without a bound zone yet)
 * so customers receive heads-up notifications even when app is closed.
 */
export async function sendFcmPushToZoneCustomers(
  env: Env,
  zoneId: string,
  payload: FcmPushPayload,
): Promise<{ sent: number; failed: number; tokenCount: number }> {
  const sa = parseServiceAccount(env);
  if (!sa) return { sent: 0, failed: 0, tokenCount: 0 };

  let tokensRes: { results?: Array<{ fcm_token: string }> };
  try {
    tokensRes = await env.DB.prepare(
      `SELECT DISTINCT fcm_token
       FROM device_push_tokens
       WHERE role = 'CUSTOMER' AND (zone_id = ? OR zone_id IS NULL OR zone_id = '')
       ORDER BY updated_at DESC
       LIMIT 200`,
    )
      .bind(zoneId)
      .all<{ fcm_token: string }>();
  } catch {
    // Graceful fallback if migration 0017 hasn't added zone_id yet
    tokensRes = await env.DB.prepare(
      `SELECT DISTINCT fcm_token FROM device_push_tokens WHERE role = 'CUSTOMER' ORDER BY updated_at DESC LIMIT 200`,
    )
      .all<{ fcm_token: string }>()
      .catch(() => ({ results: [] as Array<{ fcm_token: string }> }));
  }

  const tokens = (tokensRes.results ?? []).map((r) => r.fcm_token).filter(Boolean);
  if (tokens.length === 0) {
    console.warn(`[FCM] No CUSTOMER tokens registered for zone=${zoneId}`);
    return { sent: 0, failed: 0, tokenCount: 0 };
  }

  const res = await sendFcmBatchToTokens(env, sa, tokens, payload);
  return { sent: res.sent, failed: res.failed, tokenCount: tokens.length };
}
