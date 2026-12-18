import type { Env } from './types';

interface FirebaseServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

export interface FcmPushPayload {
  title: string;
  body: string;
  channelId: 'chah_vendor_orders' | 'chah_customer_ready' | 'chah_customer_updates';
  type: 'NEW_ORDER' | 'ORDER_READY' | 'ORDER_STATUS' | 'ORDER_CANCELLED_REFUND';
  orderId?: string;
  tokenCode?: string;
  status?: string;
  vendorId?: string;
  amountPaise?: number;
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
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as Partial<FirebaseServiceAccount>;
    if (!parsed.project_id || !parsed.client_email || !parsed.private_key) return null;
    return {
      project_id: parsed.project_id.trim(),
      client_email: parsed.client_email.trim(),
      private_key: parsed.private_key,
    };
  } catch {
    return null;
  }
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
  }).catch(() => null);

  if (!tokenResp?.ok) return null;
  const tokenData = (await tokenResp.json().catch(() => ({}))) as { access_token?: string; expires_in?: number };
  const accessToken = tokenData.access_token?.trim();
  if (!accessToken) return null;

  const ttl = Math.max(300, Math.min(3300, Number(tokenData.expires_in ?? 3500) - 180));
  await env.CACHE_KV.put(kvKey, accessToken, { expirationTtl: ttl }).catch(() => null);
  return accessToken;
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
): Promise<void> {
  if (!userId) return;
  const sa = parseServiceAccount(env);
  if (!sa) return;

  const tokensRes = roleFilter === 'ANY'
    ? await env.DB.prepare(`SELECT fcm_token FROM device_push_tokens WHERE user_id = ? LIMIT 8`)
        .bind(userId)
        .all<{ fcm_token: string }>()
        .catch(() => ({ results: [] as Array<{ fcm_token: string }> }))
    : await env.DB.prepare(`SELECT fcm_token FROM device_push_tokens WHERE user_id = ? AND role = ? LIMIT 8`)
        .bind(userId, roleFilter)
        .all<{ fcm_token: string }>()
        .catch(() => ({ results: [] as Array<{ fcm_token: string }> }));

  const tokens = (tokensRes.results ?? []).map((r) => r.fcm_token).filter(Boolean);
  if (tokens.length === 0) return;

  const accessToken = await getFcmAccessToken(env, sa).catch(() => null);
  if (!accessToken) return;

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
    sentAt: String(Date.now()),
  };

  await Promise.all(
    tokens.map(async (fcmToken) => {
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
      }).catch(() => null);

      if (resp && (resp.status === 404 || resp.status === 400)) {
        const errText = await resp.text().catch(() => '');
        if (errText.includes('UNREGISTERED') || errText.includes('INVALID_ARGUMENT') || errText.includes('Requested entity was not found')) {
          await env.DB.prepare(`DELETE FROM device_push_tokens WHERE fcm_token = ?`)
            .bind(fcmToken)
            .run()
            .catch(() => null);
        }
      }
    }),
  );
}
