import { Hono } from 'hono';
import {
  constantTimeEqual,
  generateOpaqueToken,
  getIstDateKey,
  getIstMonthKey,
  hashPassword,
  hmacSha256Hex,
  sha256Hex,
  signAccessJwt,
  verifyPassword,
} from './crypto';
import { handleScheduledCron } from './cron';
import { VendorTokenBoardDO } from './durableObject';
import {
  authGuardMiddleware,
  buildProblemResponse,
  correlationIdMiddleware,
  rateLimitMiddleware,
  requireIdempotencyKey,
  requireRole,
} from './middleware';
import { executeTriggerPipeline, loadDynamicRules } from './pipeline';
import { AppHttpError, type AppRole, type AuthClaims, type Env } from './types';

export { VendorTokenBoardDO };

const app = new Hono<{
  Bindings: Env;
  Variables: {
    correlationId: string;
    auth?: AuthClaims;
    idempotencyKey?: string;
  };
}>();

app.use('*', correlationIdMiddleware);
app.onError((err, c) => buildProblemResponse(c, err));

// ---------------------------------------------------------------------------
// 1. ZERO-HARDCODING BOOTSTRAP (KV-cached + ETag / HTTP 304)
// ---------------------------------------------------------------------------
app.get('/api/v1/bootstrap', rateLimitMiddleware(120, 'bootstrap'), async (c) => {
  const cachedPayload = await c.env.CACHE_KV.get('bootstrap:v1');
  let bodyJson = cachedPayload;

  if (!bodyJson) {
    const [zonesRes, rules] = await Promise.all([
      c.env.DB.prepare(`SELECT * FROM micro_zones WHERE is_serviceable = 1 ORDER BY name ASC`).all(),
      loadDynamicRules(c.env),
    ]);
    bodyJson = JSON.stringify({
      version: 1,
      serverTime: Date.now(),
      zones: zonesRes.results ?? [],
      categories: ['All', 'Combos', 'Kulhad Chai', 'Hot Samosa', 'Snacks'],
      rules,
      banners: JSON.parse(rules.promo_banners_json ?? '[]'),
      commissionSlabs: JSON.parse(rules.commission_slabs_json ?? '[]'),
      featureFlags: {
        groupDeliveryEnabled: rules.group_delivery_enabled === 'true',
        groupDeliveryMinPaise: Number(rules.group_delivery_min_paise ?? '25000'),
      },
    });
    await c.env.CACHE_KV.put('bootstrap:v1', bodyJson, { expirationTtl: 180 });
  }

  const etag = `"${(await sha256Hex(bodyJson)).slice(0, 16)}"`;
  if (c.req.header('If-None-Match') === etag) {
    return new Response(null, { status: 304, headers: { ETag: etag, 'Cache-Control': 'public, max-age=60' } });
  }

  return new Response(bodyJson, {
    status: 200,
    headers: {
      'Content-Type': 'application/json',
      ETag: etag,
      'Cache-Control': 'public, max-age=60',
    },
  });
});

// ---------------------------------------------------------------------------
// 2. AUTHENTICATION, OTP, GOOGLE OAUTH, SINGLE-SESSION & STRICT SINGLE-ROLE
// ---------------------------------------------------------------------------
const EMAIL_REGEX = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
const INDIAN_PHONE_REGEX = /^[6-9]\d{9}$/;

function normalizeStrictSingleRole(rolesJson: string): AppRole[] {
  const parsed = JSON.parse(rolesJson) as AppRole[];
  if (parsed.includes('OPS_ADMIN')) return ['OPS_ADMIN'];
  if (parsed.includes('VENDOR')) return ['VENDOR'];
  return ['CUSTOMER'];
}

function generateSixDigitOtp(): string {
  const buf = new Uint32Array(1);
  crypto.getRandomValues(buf);
  return String(buf[0] % 1_000_000).padStart(6, '0');
}

async function signVerificationToken(secret: string, channel: string, target: string): Promise<string> {
  const exp = Date.now() + 10 * 60 * 1000;
  const payload = btoa(JSON.stringify({ channel, target, exp })).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
  const sig = await hmacSha256Hex(secret, `otp_verify:${payload}`);
  return `${payload}.${sig}`;
}

async function verifyVerificationToken(
  secret: string,
  token: string,
): Promise<{ channel: string; target: string } | null> {
  const parts = token.split('.');
  if (parts.length !== 2) return null;
  const [payload, sig] = parts;
  const expectedSig = await hmacSha256Hex(secret, `otp_verify:${payload}`);
  if (!constantTimeEqual(expectedSig, sig)) return null;
  try {
    const padded = payload.replace(/-/g, '+').replace(/_/g, '/') + '='.repeat((4 - (payload.length % 4)) % 4);
    const decoded = JSON.parse(atob(padded)) as { channel?: string; target?: string; exp?: number };
    if (!decoded.channel || !decoded.target || typeof decoded.exp !== 'number' || decoded.exp <= Date.now()) {
      return null;
    }
    return { channel: decoded.channel, target: decoded.target };
  } catch {
    return null;
  }
}

async function revokeAllUserAndDeviceSessions(env: Env, userId: string, previousSessionId?: string | null) {
  const prevSid = previousSessionId?.trim() || null;
  const activeSessions = prevSid
    ? await env.DB.prepare(
        `SELECT session_id FROM user_sessions WHERE is_revoked = 0 AND (user_id = ? OR session_id = ?)`,
      )
        .bind(userId, prevSid)
        .all<{ session_id: string }>()
    : await env.DB.prepare(`SELECT session_id FROM user_sessions WHERE is_revoked = 0 AND user_id = ?`)
        .bind(userId)
        .all<{ session_id: string }>();

  const sids = (activeSessions.results ?? []).map((r) => r.session_id);
  if (sids.length === 0 && !prevSid) return;

  if (prevSid) {
    await env.DB.prepare(
      `UPDATE user_sessions SET is_revoked = 1, revoked_reason = 'NEW_LOGIN_SUPERSEDED'
       WHERE is_revoked = 0 AND (user_id = ? OR session_id = ?)`,
    )
      .bind(userId, prevSid)
      .run();
  } else {
    await env.DB.prepare(
      `UPDATE user_sessions SET is_revoked = 1, revoked_reason = 'NEW_LOGIN_SUPERSEDED'
       WHERE is_revoked = 0 AND user_id = ?`,
    )
      .bind(userId)
      .run();
  }

  const allToDeny = new Set(sids);
  if (prevSid) allToDeny.add(prevSid);
  await Promise.all(
    Array.from(allToDeny).map((sid) =>
      env.CACHE_KV.put(`revoked_sid:${sid}`, '1', { expirationTtl: 1800 }),
    ),
  );
}

async function createAuthSession(
  env: Env,
  user: { id: string; email: string; full_name: string; roles_json: string },
  deviceName: string,
  userAgent: string,
  ipAddress: string,
  previousSessionId?: string | null,
) {
  // Single active session guarantee: auto-logout all prior sessions for this account & previous device session
  await revokeAllUserAndDeviceSessions(env, user.id, previousSessionId);

  const roles = normalizeStrictSingleRole(user.roles_json);
  const sessionId = `sid_${crypto.randomUUID()}`;
  const tokenFamilyId = `fam_${crypto.randomUUID()}`;
  const refreshToken = generateOpaqueToken(32);
  const refreshTokenHash = await sha256Hex(refreshToken);
  const now = Date.now();
  const expiresAt = now + 14 * 24 * 60 * 60 * 1000;

  await env.DB.prepare(
    `INSERT INTO user_sessions
     (session_id, user_id, token_family_id, refresh_token_hash, device_name, user_agent, ip_address, is_revoked, expires_at, last_seen_at, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?)`,
  )
    .bind(sessionId, user.id, tokenFamilyId, refreshTokenHash, deviceName, userAgent, ipAddress, expiresAt, now, now)
    .run();

  const accessToken = await signAccessJwt(
    { sub: user.id, sid: sessionId, roles, email: user.email, name: user.full_name },
    env.JWT_SIGNING_SECRET,
    900,
  );

  return {
    accessToken,
    refreshToken,
    expiresInSeconds: 900,
    sessionId,
    user: { id: user.id, fullName: user.full_name, email: user.email, roles },
  };
}

// Real Email / Phone OTP Send (hashed CSPRNG 6-digit OTP stored in D1, zero mock OTPs)
app.post('/api/v1/auth/otp/send', rateLimitMiddleware(10, 'otp_send'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const channel = String(body.channel ?? 'EMAIL').toUpperCase();
  const rawTarget = String(body.target ?? '').trim();

  if (channel !== 'EMAIL' && channel !== 'PHONE') {
    throw new AppHttpError(400, 'INVALID_OTP_CHANNEL', 'Invalid Channel', 'OTP channel must be EMAIL or PHONE.');
  }

  const target = channel === 'EMAIL' ? rawTarget.toLowerCase() : rawTarget.replace(/\D/g, '');
  if (channel === 'EMAIL' && !EMAIL_REGEX.test(target)) {
    throw new AppHttpError(400, 'INVALID_EMAIL', 'Invalid Email', 'Enter a valid email address (e.g., name@domain.com).');
  }
  if (channel === 'PHONE' && !INDIAN_PHONE_REGEX.test(target)) {
    throw new AppHttpError(400, 'INVALID_PHONE', 'Invalid Mobile Number', 'Enter a valid 10-digit Indian mobile number starting with 6-9.');
  }

  const otpCode = generateSixDigitOtp();
  const otpHash = await sha256Hex(`${channel}:${target}:${otpCode}:${c.env.JWT_SIGNING_SECRET}`);
  const now = Date.now();
  const expiresAt = now + 5 * 60 * 1000;

  if (channel === 'EMAIL') {
    if (!c.env.RESEND_API_KEY) {
      throw new AppHttpError(
        503,
        'OTP_EMAIL_PROVIDER_UNCONFIGURED',
        'Email OTP Not Configured',
        'Set RESEND_API_KEY in Cloudflare Worker Secrets (npx wrangler secret put RESEND_API_KEY) to send real email OTPs.',
      );
    }
    const resendResp = await fetch('https://api.resend.com/emails', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${c.env.RESEND_API_KEY}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from: c.env.RESEND_FROM_EMAIL || 'ChahSamosa <onboarding@resend.dev>',
        to: [target],
        subject: 'Your ChahSamosa Verification Code',
        text: `Your ChahSamosa 6-digit verification OTP is ${otpCode}. It expires in 5 minutes. Never share this code with anyone.`,
      }),
    });
    if (!resendResp.ok) {
      throw new AppHttpError(502, 'OTP_EMAIL_SEND_FAILED', 'Email Delivery Failed', 'Could not deliver OTP email. Verify your Resend API key and sender domain.');
    }
  } else {
    if (!c.env.SMS_API_KEY) {
      throw new AppHttpError(
        503,
        'OTP_SMS_PROVIDER_UNCONFIGURED',
        'SMS OTP Not Configured',
        'Set SMS_API_KEY (Fast2SMS) in Cloudflare Worker Secrets (npx wrangler secret put SMS_API_KEY) to send real SMS OTPs, or verify via Email / Google Sign-In.',
      );
    }
    const smsResp = await fetch('https://www.fast2sms.com/dev/bulkV2', {
      method: 'POST',
      headers: {
        authorization: c.env.SMS_API_KEY,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        route: 'otp',
        variables_values: otpCode,
        numbers: target,
      }),
    });
    if (!smsResp.ok) {
      throw new AppHttpError(502, 'OTP_SMS_SEND_FAILED', 'SMS Delivery Failed', 'Could not deliver SMS OTP. Verify your Fast2SMS API key.');
    }
  }

  await c.env.DB.prepare(
    `INSERT INTO otp_verifications (id, channel, target, otp_hash, attempts, is_verified, expires_at, created_at)
     VALUES (?, ?, ?, ?, 0, 0, ?, ?)`,
  )
    .bind(`otp_${crypto.randomUUID().slice(0, 12)}`, channel, target, otpHash, expiresAt, now)
    .run();

  return c.json({
    sent: true,
    channel,
    expiresInSeconds: 300,
    message: channel === 'EMAIL' ? `6-digit OTP sent to ${target}` : `6-digit SMS OTP sent to +91-${target}`,
  });
});

app.post('/api/v1/auth/otp/verify', rateLimitMiddleware(20, 'otp_verify'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const channel = String(body.channel ?? 'EMAIL').toUpperCase();
  const rawTarget = String(body.target ?? '').trim();
  const code = String(body.code ?? '').replace(/\D/g, '');

  const target = channel === 'EMAIL' ? rawTarget.toLowerCase() : rawTarget.replace(/\D/g, '');
  if (!/^\d{6}$/.test(code)) {
    throw new AppHttpError(400, 'INVALID_OTP_FORMAT', 'Invalid OTP', 'Enter the 6-digit numeric OTP.');
  }

  const now = Date.now();
  const row = await c.env.DB.prepare(
    `SELECT id, otp_hash, attempts, expires_at FROM otp_verifications
     WHERE channel = ? AND target = ? AND is_verified = 0
     ORDER BY created_at DESC LIMIT 1`,
  )
    .bind(channel, target)
    .first<{ id: string; otp_hash: string; attempts: number; expires_at: number }>();

  if (!row || row.expires_at <= now) {
    throw new AppHttpError(400, 'OTP_EXPIRED', 'OTP Expired', 'OTP has expired or was not requested. Please request a fresh OTP.');
  }
  if (row.attempts >= 5) {
    throw new AppHttpError(429, 'OTP_MAX_ATTEMPTS', 'Too Many Attempts', 'Too many wrong OTP attempts. Request a new OTP.');
  }

  const candidateHash = await sha256Hex(`${channel}:${target}:${code}:${c.env.JWT_SIGNING_SECRET}`);
  if (!constantTimeEqual(candidateHash, row.otp_hash)) {
    await c.env.DB.prepare(`UPDATE otp_verifications SET attempts = attempts + 1 WHERE id = ?`).bind(row.id).run();
    throw new AppHttpError(401, 'OTP_MISMATCH', 'Incorrect OTP', 'The 6-digit OTP does not match. Please try again.');
  }

  await c.env.DB.prepare(`UPDATE otp_verifications SET is_verified = 1 WHERE id = ?`).bind(row.id).run();
  const verificationToken = await signVerificationToken(c.env.JWT_SIGNING_SECRET, channel, target);

  return c.json({
    verified: true,
    verificationToken,
    expiresInSeconds: 600,
  });
});

app.post('/api/v1/auth/register', rateLimitMiddleware(20, 'auth'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const fullName = String(body.fullName ?? '').trim();
  const email = String(body.email ?? '').trim().toLowerCase();
  const phone = String(body.phone ?? '').replace(/\D/g, '');
  const password = String(body.password ?? '');
  const requestedRole = String(body.role ?? 'CUSTOMER').toUpperCase();
  const deviceName = String(body.deviceName ?? 'Android Device').slice(0, 64);
  const previousSessionId = typeof body.previousSessionId === 'string' ? body.previousSessionId : null;
  const verificationToken = typeof body.verificationToken === 'string' ? body.verificationToken.trim() : '';

  if (fullName.length < 2) {
    throw new AppHttpError(400, 'INVALID_NAME', 'Invalid Name', 'Please enter your full name (at least 2 characters).');
  }
  if (!EMAIL_REGEX.test(email)) {
    throw new AppHttpError(400, 'INVALID_EMAIL', 'Invalid Email Format', 'Please enter a valid email address (e.g., rahul@gmail.com).');
  }
  if (!INDIAN_PHONE_REGEX.test(phone)) {
    throw new AppHttpError(400, 'INVALID_PHONE', 'Invalid Mobile Number', 'Enter a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.');
  }
  if (password.length < 8) {
    throw new AppHttpError(400, 'WEAK_PASSWORD', 'Weak Password', 'Password must be at least 8 characters long.');
  }

  // Enforce OTP verification whenever an OTP delivery provider (Resend or SMS) is configured
  const otpProviderConfigured = Boolean(c.env.RESEND_API_KEY || c.env.SMS_API_KEY);
  if (verificationToken) {
    const verified = await verifyVerificationToken(c.env.JWT_SIGNING_SECRET, verificationToken);
    if (!verified || (verified.target !== email && verified.target !== phone)) {
      throw new AppHttpError(401, 'INVALID_VERIFICATION_TOKEN', 'Verification Expired', 'OTP verification token is invalid or expired. Verify your OTP again.');
    }
  } else if (otpProviderConfigured) {
    throw new AppHttpError(403, 'OTP_VERIFICATION_REQUIRED', 'Verification Required', 'Please verify your Email or Mobile Number with OTP before creating an account.');
  }

  // Strict single-role separation: VENDOR gets ONLY ['VENDOR'], CUSTOMER gets ONLY ['CUSTOMER']
  const roles: AppRole[] = requestedRole === 'VENDOR' ? ['VENDOR'] : ['CUSTOMER'];
  const userId = `usr_${crypto.randomUUID().slice(0, 12)}`;
  const now = Date.now();
  const [passwordHash, phoneHash] = await Promise.all([hashPassword(password), sha256Hex(phone)]);

  try {
    await c.env.DB.batch([
      c.env.DB.prepare(
        `INSERT INTO users (id, full_name, phone, phone_hash, email, password_hash, roles_json, home_zone_id, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, 'zone_blr_hsr', ?, ?)`,
      ).bind(userId, fullName, phone, phoneHash, email, passwordHash, JSON.stringify(roles), now, now),
      c.env.DB.prepare(
        `INSERT INTO wallets (user_id, balance_paise, chahcoins_balance, streak_count, corporate_allowance_paise, updated_at)
         VALUES (?, 0, 0, 0, 0, ?)`,
      ).bind(userId, now),
    ]);
  } catch {
    throw new AppHttpError(409, 'ACCOUNT_EXISTS', 'Account Already Exists', 'Email or phone number is already registered.');
  }

  const session = await createAuthSession(
    c.env,
    { id: userId, email, full_name: fullName, roles_json: JSON.stringify(roles) },
    deviceName,
    c.req.header('User-Agent') ?? 'ChahSamosa-Android',
    c.req.header('CF-Connecting-IP') ?? '0.0.0.0',
    previousSessionId,
  );
  return c.json(session, 201);
});

app.post('/api/v1/auth/login', rateLimitMiddleware(30, 'auth'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const email = String(body.email ?? '').trim().toLowerCase();
  const password = String(body.password ?? '');
  const deviceName = String(body.deviceName ?? 'Android Device').slice(0, 64);
  const previousSessionId = typeof body.previousSessionId === 'string' ? body.previousSessionId : null;

  if (!EMAIL_REGEX.test(email)) {
    throw new AppHttpError(400, 'INVALID_EMAIL', 'Invalid Email Format', 'Please enter a valid email address.');
  }

  const user = await c.env.DB.prepare(`SELECT id, full_name, email, password_hash, roles_json FROM users WHERE email = ?`)
    .bind(email)
    .first<{ id: string; full_name: string; email: string; password_hash: string; roles_json: string }>();

  if (!user || !(await verifyPassword(password, user.password_hash))) {
    throw new AppHttpError(401, 'INVALID_CREDENTIALS', 'Invalid Credentials', 'Incorrect email or password.');
  }

  const session = await createAuthSession(
    c.env,
    user,
    deviceName,
    c.req.header('User-Agent') ?? 'ChahSamosa-Android',
    c.req.header('CF-Connecting-IP') ?? '0.0.0.0',
    previousSessionId,
  );
  return c.json(session, 200);
});

// Real Google OAuth Sign-In / Sign-Up (Verifies Google ID Token & aud against GOOGLE_WEB_CLIENT_ID)
app.post('/api/v1/auth/google', rateLimitMiddleware(25, 'auth_google'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const idToken = String(body.idToken ?? '').trim();
  const requestedRole = String(body.role ?? 'CUSTOMER').toUpperCase();
  const deviceName = String(body.deviceName ?? 'Android Device').slice(0, 64);
  const previousSessionId = typeof body.previousSessionId === 'string' ? body.previousSessionId : null;

  if (!idToken) {
    throw new AppHttpError(400, 'MISSING_GOOGLE_TOKEN', 'Bad Request', 'Google ID token is required.');
  }
  if (!c.env.GOOGLE_WEB_CLIENT_ID) {
    throw new AppHttpError(
      503,
      'GOOGLE_OAUTH_UNCONFIGURED',
      'Google OAuth Not Configured',
      'Set GOOGLE_WEB_CLIENT_ID in Cloudflare Worker Secrets (npx wrangler secret put GOOGLE_WEB_CLIENT_ID) and AI Studio Secrets.',
    );
  }

  const verifyResp = await fetch(`https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`);
  if (!verifyResp.ok) {
    throw new AppHttpError(401, 'INVALID_GOOGLE_TOKEN', 'Google Sign-In Failed', 'Could not verify Google ID token.');
  }
  const info = (await verifyResp.json()) as {
    sub?: string;
    aud?: string;
    email?: string;
    email_verified?: string;
    name?: string;
    exp?: string;
  };

  const email = (info.email ?? '').trim().toLowerCase();
  const expMs = Number(info.exp ?? '0') * 1000;
  if (
    info.aud !== c.env.GOOGLE_WEB_CLIENT_ID ||
    info.email_verified !== 'true' ||
    !EMAIL_REGEX.test(email) ||
    expMs <= Date.now()
  ) {
    throw new AppHttpError(401, 'GOOGLE_TOKEN_REJECTED', 'Google Sign-In Rejected', 'Google token audience, expiry, or email verification failed.');
  }

  let user = await c.env.DB.prepare(`SELECT id, full_name, email, roles_json FROM users WHERE email = ?`)
    .bind(email)
    .first<{ id: string; full_name: string; email: string; roles_json: string }>();

  if (!user) {
    const roles: AppRole[] = requestedRole === 'VENDOR' ? ['VENDOR'] : ['CUSTOMER'];
    const userId = `usr_${crypto.randomUUID().slice(0, 12)}`;
    const fullName = (info.name?.trim() || email.split('@')[0]).slice(0, 80);
    const placeholderPhone = `g_${(info.sub ?? crypto.randomUUID()).slice(0, 14)}`;
    const now = Date.now();
    const [randomPassHash, phoneHash] = await Promise.all([
      hashPassword(generateOpaqueToken(24)),
      sha256Hex(placeholderPhone),
    ]);

    await c.env.DB.batch([
      c.env.DB.prepare(
        `INSERT INTO users (id, full_name, phone, phone_hash, email, password_hash, roles_json, home_zone_id, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, 'zone_blr_hsr', ?, ?)`,
      ).bind(userId, fullName, placeholderPhone, phoneHash, email, randomPassHash, JSON.stringify(roles), now, now),
      c.env.DB.prepare(
        `INSERT INTO wallets (user_id, balance_paise, chahcoins_balance, streak_count, corporate_allowance_paise, updated_at)
         VALUES (?, 0, 0, 0, 0, ?)`,
      ).bind(userId, now),
    ]);

    user = { id: userId, full_name: fullName, email, roles_json: JSON.stringify(roles) };
  }

  const session = await createAuthSession(
    c.env,
    user,
    deviceName,
    c.req.header('User-Agent') ?? 'ChahSamosa-Android',
    c.req.header('CF-Connecting-IP') ?? '0.0.0.0',
    previousSessionId,
  );
  return c.json(session, 200);
});

// Refresh Token Rotation + Reuse Detection
app.post('/api/v1/auth/refresh', rateLimitMiddleware(40, 'auth'), async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const incomingToken = String(body.refreshToken ?? '').trim();
  if (!incomingToken) {
    throw new AppHttpError(400, 'MISSING_REFRESH_TOKEN', 'Bad Request', 'refreshToken is required.');
  }
  const incomingHash = await sha256Hex(incomingToken);
  const now = Date.now();

  // Reuse Detection: if an already-rotated token is replayed, revoke the entire token family immediately!
  const replayed = await c.env.DB.prepare(
    `SELECT session_id, token_family_id, user_id FROM user_sessions WHERE previous_token_hash = ?`,
  )
    .bind(incomingHash)
    .first<{ session_id: string; token_family_id: string; user_id: string }>();

  if (replayed) {
    const familySessions = await c.env.DB.prepare(
      `SELECT session_id FROM user_sessions WHERE token_family_id = ?`,
    )
      .bind(replayed.token_family_id)
      .all<{ session_id: string }>();

    await c.env.DB.prepare(
      `UPDATE user_sessions SET is_revoked = 1, revoked_reason = 'TOKEN_REUSE_DETECTED' WHERE token_family_id = ?`,
    )
      .bind(replayed.token_family_id)
      .run();

    for (const s of familySessions.results ?? []) {
      await c.env.CACHE_KV.put(`revoked_sid:${s.session_id}`, '1', { expirationTtl: 1800 });
    }
    throw new AppHttpError(
      401,
      'REFRESH_TOKEN_REUSE_DETECTED',
      'Security Alert',
      'Refresh token replay detected. All sessions in this login family have been revoked.',
    );
  }

  const session = await c.env.DB.prepare(
    `SELECT s.session_id, s.user_id, s.is_revoked, s.expires_at, u.email, u.full_name, u.roles_json
     FROM user_sessions s
     JOIN users u ON u.id = s.user_id
     WHERE s.refresh_token_hash = ?`,
  )
    .bind(incomingHash)
    .first<{
      session_id: string;
      user_id: string;
      is_revoked: number;
      expires_at: number;
      email: string;
      full_name: string;
      roles_json: string;
    }>();

  if (!session || session.is_revoked === 1 || session.expires_at <= now) {
    throw new AppHttpError(401, 'INVALID_REFRESH_TOKEN', 'Session Expired', 'Please sign in again.');
  }

  const nextRefreshToken = generateOpaqueToken(32);
  const nextRefreshHash = await sha256Hex(nextRefreshToken);
  await c.env.DB.prepare(
    `UPDATE user_sessions
     SET previous_token_hash = refresh_token_hash, refresh_token_hash = ?, last_seen_at = ?
     WHERE session_id = ?`,
  )
    .bind(nextRefreshHash, now, session.session_id)
    .run();

  const roles = normalizeStrictSingleRole(session.roles_json);
  const accessToken = await signAccessJwt(
    { sub: session.user_id, sid: session.session_id, roles, email: session.email, name: session.full_name },
    c.env.JWT_SIGNING_SECRET,
    900,
  );

  return c.json({
    accessToken,
    refreshToken: nextRefreshToken,
    expiresInSeconds: 900,
    sessionId: session.session_id,
    user: { id: session.user_id, fullName: session.full_name, email: session.email, roles },
  });
});

app.post('/api/v1/auth/logout', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  await c.env.DB.prepare(`UPDATE user_sessions SET is_revoked = 1, revoked_reason = 'USER_LOGOUT' WHERE session_id = ? AND user_id = ?`)
    .bind(auth.sid, auth.sub)
    .run();
  await c.env.CACHE_KV.put(`revoked_sid:${auth.sid}`, '1', { expirationTtl: 1800 });
  return c.json({ loggedOut: true });
});

app.get('/api/v1/auth/sessions', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  const rows = await c.env.DB.prepare(
    `SELECT session_id, device_name, ip_address, last_seen_at, created_at
     FROM user_sessions WHERE user_id = ? AND is_revoked = 0 ORDER BY last_seen_at DESC`,
  )
    .bind(auth.sub)
    .all();
  return c.json({ currentSessionId: auth.sid, sessions: rows.results ?? [] });
});

app.delete('/api/v1/auth/sessions/:sid', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  const sid = c.req.param('sid');
  await c.env.DB.prepare(`UPDATE user_sessions SET is_revoked = 1, revoked_reason = 'REMOTE_LOGOUT' WHERE session_id = ? AND user_id = ?`)
    .bind(sid, auth.sub)
    .run();
  await c.env.CACHE_KV.put(`revoked_sid:${sid}`, '1', { expirationTtl: 1800 });
  return c.json({ revoked: true, sessionId: sid });
});

// ---------------------------------------------------------------------------
// 3. CUSTOMER DISCOVERY, MENUS & ANTI-BYPASS TELEMETRY
// ---------------------------------------------------------------------------
app.get('/api/v1/zones/:zoneId/vendors', rateLimitMiddleware(120, 'discovery'), async (c) => {
  const zoneId = c.req.param('zoneId');
  const kvKey = `vendors:${zoneId}`;
  const cached = await c.env.CACHE_KV.get(kvKey);
  if (cached) {
    return new Response(cached, { headers: { 'Content-Type': 'application/json', 'X-Cache': 'HIT' } });
  }

  const now = Date.now();
  const [vendorsRes, alertsRes] = await Promise.all([
    c.env.DB.prepare(
      `SELECT v.*,
              (SELECT COALESCE(SUM(m.stock_qty), 0) FROM menu_items m WHERE m.vendor_id = v.id AND m.is_available = 1) AS total_live_stock,
              (SELECT COUNT(*) FROM menu_items m WHERE m.vendor_id = v.id AND m.is_combo = 1 AND m.is_available = 1) AS combo_count
       FROM vendors v
       WHERE v.zone_id = ? AND v.is_open = 1
       ORDER BY (CASE WHEN v.bypass_flag_status = 'FLAGGED_BYPASS' THEN 0 ELSE 1 END) DESC,
                (CASE WHEN v.sponsored_until > ? THEN 1 ELSE 0 END) DESC,
                v.rating DESC`,
    )
      .bind(zoneId, now)
      .all(),
    c.env.DB.prepare(
      `SELECT f.*, v.name AS vendor_name
       FROM fresh_batch_alerts f
       JOIN vendors v ON v.id = f.vendor_id
       WHERE f.zone_id = ? AND f.expires_at > ?
       ORDER BY f.created_at DESC LIMIT 10`,
    )
      .bind(zoneId, now)
      .all(),
  ]);

  const payload = JSON.stringify({
    zoneId,
    vendors: vendorsRes.results ?? [],
    freshBatches: alertsRes.results ?? [],
  });
  await c.env.CACHE_KV.put(kvKey, payload, { expirationTtl: 60 });
  return new Response(payload, { headers: { 'Content-Type': 'application/json', 'X-Cache': 'MISS' } });
});

app.get('/api/v1/vendors/:vendorId/menu', rateLimitMiddleware(120, 'menu'), async (c) => {
  const vendorId = c.req.param('vendorId');
  const kvKey = `menu:${vendorId}`;
  const cached = await c.env.CACHE_KV.get(kvKey);
  if (cached) {
    return new Response(cached, { headers: { 'Content-Type': 'application/json', 'X-Cache': 'HIT' } });
  }

  const [vendor, itemsRes] = await Promise.all([
    c.env.DB.prepare(`SELECT * FROM vendors WHERE id = ?`).bind(vendorId).first(),
    c.env.DB.prepare(
      `SELECT * FROM menu_items WHERE vendor_id = ? AND is_available = 1 ORDER BY is_combo DESC, price_paise ASC`,
    )
      .bind(vendorId)
      .all(),
  ]);
  if (!vendor) {
    throw new AppHttpError(404, 'VENDOR_NOT_FOUND', 'Not Found', 'Tapri not found.');
  }

  const payload = JSON.stringify({ vendor, items: itemsRes.results ?? [] });
  await c.env.CACHE_KV.put(kvKey, payload, { expirationTtl: 60 });
  return new Response(payload, { headers: { 'Content-Type': 'application/json', 'X-Cache': 'MISS' } });
});

app.post('/api/v1/vendors/:vendorId/engagement', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  const vendorId = c.req.param('vendorId');
  const body = (await c.req.json()) as Record<string, unknown>;
  const eventType = String(body.eventType ?? 'MENU_VIEW');
  const distanceMeters = Math.max(0, Math.floor(Number(body.distanceMeters ?? 0)));

  if (!['MENU_VIEW', 'QR_SCAN'].includes(eventType)) {
    throw new AppHttpError(400, 'INVALID_EVENT', 'Bad Request', 'eventType must be MENU_VIEW or QR_SCAN.');
  }
  await c.env.DB.prepare(
    `INSERT INTO vendor_engagement_events (id, vendor_id, user_id, event_type, distance_meters, created_at)
     VALUES (?, ?, ?, ?, ?, ?)`,
  )
    .bind(`eng_${crypto.randomUUID().slice(0, 12)}`, vendorId, auth.sub, eventType, distanceMeters, Date.now())
    .run();
  return c.json({ recorded: true });
});

// ---------------------------------------------------------------------------
// 4. RAZORPAY ORDER CREATION & WEBHOOK + SAGA TRIGGER EXECUTION
// ---------------------------------------------------------------------------
app.post('/api/v1/payments/razorpay/order', authGuardMiddleware, requireIdempotencyKey, async (c) => {
  const body = (await c.req.json()) as Record<string, unknown>;
  const amountPaise = Math.floor(Number(body.amountPaise ?? 0));
  if (amountPaise < 1000 || amountPaise > 500_000) {
    throw new AppHttpError(400, 'INVALID_AMOUNT', 'Bad Request', 'Amount must be between ₹10 and ₹5,000.');
  }
  if (!c.env.RAZORPAY_KEY_ID || !c.env.RAZORPAY_KEY_SECRET) {
    throw new AppHttpError(503, 'RAZORPAY_UNCONFIGURED', 'Payment Gateway Not Configured', 'Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.');
  }

  const basicAuth = btoa(`${c.env.RAZORPAY_KEY_ID}:${c.env.RAZORPAY_KEY_SECRET}`);
  const rzpResp = await fetch('https://api.razorpay.com/v1/orders', {
    method: 'POST',
    headers: {
      Authorization: `Basic ${basicAuth}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      amount: amountPaise,
      currency: 'INR',
      receipt: c.get('idempotencyKey')!.slice(0, 40),
    }),
  });

  if (!rzpResp.ok) {
    throw new AppHttpError(502, 'RAZORPAY_UPSTREAM_ERROR', 'Payment Gateway Error', 'Could not create Razorpay order.');
  }
  const rzpData = (await rzpResp.json()) as Record<string, unknown>;
  return c.json({
    razorpayOrderId: rzpData.id,
    amountPaise,
    currency: 'INR',
    keyId: c.env.RAZORPAY_KEY_ID,
  });
});

app.post('/api/v1/webhooks/razorpay', async (c) => {
  const rawBody = await c.req.text();
  const signature = c.req.header('X-Razorpay-Signature') ?? '';
  const secret = c.env.RAZORPAY_WEBHOOK_SECRET;
  if (!secret) {
    throw new AppHttpError(500, 'WEBHOOK_UNCONFIGURED', 'Misconfigured Webhook', 'RAZORPAY_WEBHOOK_SECRET is not set.');
  }
  const expected = await hmacSha256Hex(secret, rawBody);
  if (!constantTimeEqual(expected, signature)) {
    throw new AppHttpError(400, 'INVALID_WEBHOOK_SIGNATURE', 'Invalid Signature', 'Razorpay webhook signature mismatch.');
  }

  const event = JSON.parse(rawBody) as { event?: string; payload?: { payment?: { entity?: { id?: string; order_id?: string; vpa?: string } } } };
  if (event.event === 'payment.captured') {
    const entity = event.payload?.payment?.entity;
    if (entity?.order_id && entity?.id) {
      await c.env.DB.prepare(
        `UPDATE orders SET payment_status = 'PAID', razorpay_payment_id = ?, customer_vpa = COALESCE(customer_vpa, ?), updated_at = ?
         WHERE razorpay_order_id = ?`,
      )
        .bind(entity.id, entity.vpa ?? null, Date.now(), entity.order_id)
        .run();
    }
  }
  return c.json({ received: true });
});

app.post('/api/v1/triggers/execute', authGuardMiddleware, rateLimitMiddleware(40, 'triggers'), requireIdempotencyKey, async (c) => {
  const auth = c.get('auth')!;
  const idempotencyKey = c.get('idempotencyKey')!;
  const body = (await c.req.json()) as { triggerCode?: string; payload?: Record<string, unknown> };
  const triggerCode = String(body.triggerCode ?? '').trim();

  if (!triggerCode) {
    throw new AppHttpError(400, 'MISSING_TRIGGER_CODE', 'Bad Request', 'triggerCode is required.');
  }

  // Idempotency replay guard for checkout orders
  if (triggerCode === 'TRG_WALKIN_ORDER_PAY') {
    const existing = await c.env.DB.prepare(`SELECT id, token_code, status, gross_paise FROM orders WHERE idempotency_key = ? AND customer_id = ?`)
      .bind(idempotencyKey, auth.sub)
      .first();
    if (existing) {
      return c.json({ idempotentReplay: true, order: existing });
    }
  }

  const rules = await loadDynamicRules(c.env);
  const execution = await executeTriggerPipeline({
    env: c.env,
    executionCtx: c.executionCtx,
    execId: `exec_${crypto.randomUUID().slice(0, 12)}`,
    triggerCode,
    idempotencyKey,
    userId: auth.sub,
    userEmail: auth.email,
    userName: auth.name,
    roles: auth.roles,
    payload: body.payload ?? {},
    rules,
    state: {},
  });

  return c.json(execution, 200);
});

// ---------------------------------------------------------------------------
// 5. CUSTOMER ORDERS, CHAHWALLET & ZONE LEADERBOARD (STRICTLY USER-SCOPED)
// ---------------------------------------------------------------------------
app.get('/api/v1/orders/me', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  const ordersRes = await c.env.DB.prepare(
    `SELECT o.*, v.name AS vendor_name, v.address AS vendor_address
     FROM orders o
     JOIN vendors v ON v.id = o.vendor_id
     WHERE o.customer_id = ?
     ORDER BY o.created_at DESC LIMIT 30`,
  )
    .bind(auth.sub)
    .all();

  const orders = ordersRes.results ?? [];
  return c.json({ orders });
});

app.get('/api/v1/wallet/me', authGuardMiddleware, async (c) => {
  const auth = c.get('auth')!;
  const [wallet, ledger] = await Promise.all([
    c.env.DB.prepare(`SELECT * FROM wallets WHERE user_id = ?`).bind(auth.sub).first(),
    c.env.DB.prepare(
      `SELECT * FROM wallet_ledger_entries WHERE user_id = ? ORDER BY created_at DESC LIMIT 40`,
    )
      .bind(auth.sub)
      .all(),
  ]);
  return c.json({
    wallet: wallet ?? { user_id: auth.sub, balance_paise: 0, chahcoins_balance: 0, streak_count: 0, corporate_allowance_paise: 0 },
    ledger: ledger.results ?? [],
  });
});

app.get('/api/v1/leaderboard/:zoneId', rateLimitMiddleware(60, 'leaderboard'), async (c) => {
  const zoneId = c.req.param('zoneId');
  const monthKey = getIstMonthKey();
  const [customers, vendors] = await Promise.all([
    c.env.DB.prepare(
      `SELECT user_id, display_name, verified_orders, streak_days, points
       FROM monthly_customer_scores
       WHERE month_key = ? AND zone_id = ?
       ORDER BY points DESC LIMIT 20`,
    )
      .bind(monthKey, zoneId)
      .all(),
    c.env.DB.prepare(
      `SELECT vendor_id, vendor_name, verified_orders, hygiene_score, freshness_sla_pct, score
       FROM monthly_vendor_scores
       WHERE month_key = ? AND zone_id = ?
       ORDER BY score DESC LIMIT 15`,
    )
      .bind(monthKey, zoneId)
      .all(),
  ]);
  return c.json({
    monthKey,
    zoneId,
    topCustomers: customers.results ?? [],
    topVendors: vendors.results ?? [],
  });
});

// ---------------------------------------------------------------------------
// 6. VENDOR COUNTER PORTAL (STRICT OWNER-SCOPED)
// ---------------------------------------------------------------------------
app.get('/api/v1/vendor/dashboard', authGuardMiddleware, requireRole('VENDOR', 'OPS_ADMIN'), async (c) => {
  const auth = c.get('auth')!;
  const vendor = await c.env.DB.prepare(`SELECT * FROM vendors WHERE owner_user_id = ? LIMIT 1`)
    .bind(auth.sub)
    .first<Record<string, unknown>>();
  if (!vendor) {
    throw new AppHttpError(404, 'VENDOR_PROFILE_NOT_FOUND', 'No Tapri Linked', 'No vendor tapri is linked to your account yet.');
  }
  const vendorId = String(vendor.id);
  const todayIst = getIstDateKey();

  const [queueRes, menuRes, todayLedgerRes, batchesRes] = await Promise.all([
    c.env.DB.prepare(
      `SELECT o.*, u.full_name AS customer_name
       FROM orders o
       JOIN users u ON u.id = o.customer_id
       WHERE o.vendor_id = ? AND o.status IN ('NEW', 'FRYING', 'READY')
       ORDER BY o.created_at ASC LIMIT 50`,
    )
      .bind(vendorId)
      .all(),
    c.env.DB.prepare(`SELECT * FROM menu_items WHERE vendor_id = ? ORDER BY is_combo DESC, name ASC`)
      .bind(vendorId)
      .all(),
    c.env.DB.prepare(
      `SELECT COALESCE(SUM(gross_paise), 0) AS gross_paise,
              COALESCE(SUM(commission_paise), 0) AS commission_paise,
              COALESCE(SUM(gst_paise), 0) AS gst_paise,
              COALESCE(SUM(CASE WHEN entry_type = 'REFERRAL_BONUS' THEN net_delta_paise ELSE 0 END), 0) AS bonus_paise,
              COALESCE(SUM(net_delta_paise), 0) AS net_payable_paise
       FROM vendor_settlement_ledger
       WHERE vendor_id = ? AND settlement_date = ?`,
    )
      .bind(vendorId, todayIst)
      .first(),
    c.env.DB.prepare(
      `SELECT * FROM vendor_payout_batches WHERE vendor_id = ? ORDER BY created_at DESC LIMIT 15`,
    )
      .bind(vendorId)
      .all(),
  ]);

  return c.json({
    vendor,
    queue: queueRes.results ?? [],
    menuItems: menuRes.results ?? [],
    todaySettlement: todayLedgerRes,
    payoutBatches: batchesRes.results ?? [],
  });
});

// Create Vendor Tapri Profile (Real Onboarding for Newly Registered Vendors)
app.post('/api/v1/vendor/profile', authGuardMiddleware, requireRole('VENDOR', 'OPS_ADMIN'), async (c) => {
  const auth = c.get('auth')!;
  const body = (await c.req.json()) as Record<string, unknown>;
  const name = String(body.name ?? '').trim();
  const specialty = String(body.specialty ?? '').trim();
  const address = String(body.address ?? '').trim();
  const zoneId = String(body.zoneId ?? 'zone_blr_hsr').trim();
  const payoutVpa = String(body.payoutVpa ?? '').trim();

  if (name.length < 3 || address.length < 4) {
    throw new AppHttpError(400, 'INVALID_TAPRI_PROFILE', 'Invalid Tapri Details', 'Enter a Tapri name (3+ chars) and counter address.');
  }
  if (!payoutVpa.includes('@') || payoutVpa.length < 5) {
    throw new AppHttpError(400, 'INVALID_VPA', 'Invalid UPI VPA', 'Enter a valid payout UPI ID (e.g., mytapri@okaxis).');
  }

  const existing = await c.env.DB.prepare(`SELECT id FROM vendors WHERE owner_user_id = ? LIMIT 1`)
    .bind(auth.sub)
    .first<{ id: string }>();
  if (existing) {
    throw new AppHttpError(409, 'VENDOR_PROFILE_EXISTS', 'Tapri Already Linked', 'Your account already has a linked Tapri counter.');
  }

  const [zone, owner] = await Promise.all([
    c.env.DB.prepare(`SELECT id, center_lat, center_lng FROM micro_zones WHERE id = ?`)
      .bind(zoneId)
      .first<{ id: string; center_lat: number; center_lng: number }>(),
    c.env.DB.prepare(`SELECT phone_hash FROM users WHERE id = ?`)
      .bind(auth.sub)
      .first<{ phone_hash: string }>(),
  ]);
  if (!zone) {
    throw new AppHttpError(400, 'INVALID_ZONE', 'Invalid Micro-Zone', 'Selected micro-zone does not exist.');
  }

  const vendorId = `vnd_${crypto.randomUUID().slice(0, 12)}`;
  const now = Date.now();
  await c.env.DB.prepare(
    `INSERT INTO vendors
     (id, owner_user_id, owner_phone_hash, zone_id, name, specialty, address, lat, lng, is_open, rating, hygiene_score, payout_vpa, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 4.8, 95, ?, ?, ?)`,
  )
    .bind(
      vendorId,
      auth.sub,
      owner?.phone_hash ?? (await sha256Hex(auth.sub)),
      zone.id,
      name.slice(0, 80),
      (specialty || 'Kadak Adrak Chai & Crispy Aloo Samosa').slice(0, 120),
      address.slice(0, 160),
      zone.center_lat,
      zone.center_lng,
      payoutVpa.slice(0, 80),
      now,
      now,
    )
    .run();

  c.executionCtx.waitUntil(c.env.CACHE_KV.delete(`vendors:${zone.id}`));
  return c.json({ vendorId, zoneId: zone.id, name }, 201);
});

// Add Real Menu Item / Combo for Vendor Counter
app.post('/api/v1/vendor/menu', authGuardMiddleware, requireRole('VENDOR', 'OPS_ADMIN'), async (c) => {
  const auth = c.get('auth')!;
  const body = (await c.req.json()) as Record<string, unknown>;
  const name = String(body.name ?? '').trim();
  const category = String(body.category ?? 'Kulhad Chai').trim();
  const description = String(body.description ?? '').trim();
  const pricePaise = Math.floor(Number(body.pricePaise ?? 0));
  const stockQty = Math.max(0, Math.floor(Number(body.stockQty ?? 20)));
  const isCombo = Boolean(body.isCombo) ? 1 : 0;
  const comboSavingsPaise = isCombo ? Math.max(0, Math.floor(Number(body.comboSavingsPaise ?? 500))) : 0;

  if (name.length < 2 || pricePaise < 500 || pricePaise > 100_000) {
    throw new AppHttpError(400, 'INVALID_MENU_ITEM', 'Invalid Item', 'Enter an item name and price between ₹5 and ₹1,000.');
  }

  const vendor = await c.env.DB.prepare(`SELECT id, zone_id FROM vendors WHERE owner_user_id = ? LIMIT 1`)
    .bind(auth.sub)
    .first<{ id: string; zone_id: string }>();
  if (!vendor) {
    throw new AppHttpError(404, 'VENDOR_PROFILE_NOT_FOUND', 'No Tapri Linked', 'Create your Tapri profile first before adding menu items.');
  }

  const itemId = `itm_${crypto.randomUUID().slice(0, 12)}`;
  const now = Date.now();
  await c.env.DB.prepare(
    `INSERT INTO menu_items
     (id, vendor_id, name, category, description, price_paise, stock_qty, is_combo, combo_savings_paise, is_available, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)`,
  )
    .bind(itemId, vendor.id, name.slice(0, 80), category.slice(0, 40), description.slice(0, 160), pricePaise, stockQty, isCombo, comboSavingsPaise, now)
    .run();

  c.executionCtx.waitUntil(
    Promise.all([c.env.CACHE_KV.delete(`menu:${vendor.id}`), c.env.CACHE_KV.delete(`vendors:${vendor.zone_id}`)]),
  );
  return c.json({ itemId, vendorId: vendor.id, name, pricePaise, stockQty }, 201);
});

app.patch('/api/v1/vendor/orders/:orderId/status', authGuardMiddleware, requireRole('VENDOR', 'OPS_ADMIN'), async (c) => {
  const auth = c.get('auth')!;
  const orderId = c.req.param('orderId');
  const body = (await c.req.json()) as { status?: string; tokenCode?: string };
  const nextStatus = String(body.status ?? '').toUpperCase();
  if (!['FRYING', 'READY', 'SERVED', 'CANCELLED'].includes(nextStatus)) {
    throw new AppHttpError(400, 'INVALID_STATUS', 'Bad Request', 'Status must be FRYING, READY, SERVED, or CANCELLED.');
  }

  const order = await c.env.DB.prepare(
    `SELECT o.id, o.vendor_id, o.token_code, v.owner_user_id
     FROM orders o JOIN vendors v ON v.id = o.vendor_id
     WHERE o.id = ?`,
  )
    .bind(orderId)
    .first<{ id: string; vendor_id: string; token_code: string; owner_user_id: string }>();

  if (!order || (order.owner_user_id !== auth.sub && !auth.roles.includes('OPS_ADMIN'))) {
    throw new AppHttpError(403, 'FORBIDDEN', 'Forbidden', 'You cannot modify this order.');
  }
  if (nextStatus === 'SERVED' && body.tokenCode && body.tokenCode.toUpperCase() !== order.token_code.toUpperCase()) {
    throw new AppHttpError(400, 'TOKEN_MISMATCH', 'Token Mismatch', 'Scanned/entered pickup token does not match this order.');
  }

  const now = Date.now();
  await c.env.DB.prepare(`UPDATE orders SET status = ?, updated_at = ? WHERE id = ?`).bind(nextStatus, now, orderId).run();

  c.executionCtx.waitUntil(
    c.env.VENDOR_BOARD_DO.get(c.env.VENDOR_BOARD_DO.idFromName(order.vendor_id)).fetch('https://vendor-board.internal/broadcast', {
      method: 'POST',
      body: JSON.stringify({
        type: 'ORDER_STATUS_CHANGED',
        orderId,
        tokenCode: order.token_code,
        status: nextStatus,
        updatedAt: now,
      }),
    }),
  );

  return c.json({ orderId, status: nextStatus, tokenCode: order.token_code });
});

app.patch('/api/v1/vendor/menu/:itemId/stock', authGuardMiddleware, requireRole('VENDOR', 'OPS_ADMIN'), async (c) => {
  const auth = c.get('auth')!;
  const itemId = c.req.param('itemId');
  const body = (await c.req.json()) as { delta?: number; setQty?: number };
  const item = await c.env.DB.prepare(
    `SELECT m.id, m.vendor_id, m.stock_qty, v.owner_user_id, v.zone_id
     FROM menu_items m JOIN vendors v ON v.id = m.vendor_id WHERE m.id = ?`,
  )
    .bind(itemId)
    .first<{ id: string; vendor_id: string; stock_qty: number; owner_user_id: string; zone_id: string }>();

  if (!item || (item.owner_user_id !== auth.sub && !auth.roles.includes('OPS_ADMIN'))) {
    throw new AppHttpError(403, 'FORBIDDEN', 'Forbidden', 'You cannot edit this menu item.');
  }

  const nextQty =
    typeof body.setQty === 'number'
      ? Math.max(0, Math.floor(body.setQty))
      : Math.max(0, item.stock_qty + Math.floor(Number(body.delta ?? 0)));

  await c.env.DB.prepare(`UPDATE menu_items SET stock_qty = ?, updated_at = ? WHERE id = ?`)
    .bind(nextQty, Date.now(), itemId)
    .run();

  c.executionCtx.waitUntil(
    Promise.all([c.env.CACHE_KV.delete(`menu:${item.vendor_id}`), c.env.CACHE_KV.delete(`vendors:${item.zone_id}`)]),
  );
  return c.json({ itemId, stockQty: nextQty });
});

// ---------------------------------------------------------------------------
// 7. OPS & TRIGGER PIPELINE CONSOLE (OPS_ADMIN ONLY)
// ---------------------------------------------------------------------------
app.get('/api/v1/ops/pipelines', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const [triggers, steps] = await Promise.all([
    c.env.DB.prepare(`SELECT * FROM triggers_master ORDER BY trigger_code ASC`).all(),
    c.env.DB.prepare(
      `SELECT p.*, s.handler_key, s.description, s.timeout_ms, s.max_retries, s.is_critical, s.supports_rollback
       FROM trigger_service_pipeline p
       JOIN services_registry s ON s.service_code = p.service_code
       ORDER BY p.trigger_code ASC, p.step_order ASC`,
    ).all(),
  ]);
  return c.json({ triggers: triggers.results ?? [], steps: steps.results ?? [] });
});

app.patch('/api/v1/ops/pipelines/:triggerCode', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const triggerCode = c.req.param('triggerCode');
  const body = (await c.req.json()) as {
    steps?: Array<{ id: string; stepOrder: number; isEnabled: boolean; configJson?: string }>;
  };
  if (!Array.isArray(body.steps) || body.steps.length === 0) {
    throw new AppHttpError(400, 'INVALID_PIPELINE_UPDATE', 'Bad Request', 'Provide an array of pipeline steps.');
  }

  const statements = body.steps.map((s) =>
    c.env.DB.prepare(
      `UPDATE trigger_service_pipeline SET step_order = ?, is_enabled = ?, config_json = COALESCE(?, config_json)
       WHERE id = ? AND trigger_code = ?`,
    ).bind(Math.floor(s.stepOrder), s.isEnabled ? 1 : 0, s.configJson ?? null, s.id, triggerCode),
  );
  await c.env.DB.batch(statements);
  await c.env.CACHE_KV.delete(`pipeline:${triggerCode}`);
  return c.json({ updated: true, triggerCode });
});

app.get('/api/v1/ops/rules', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const rows = await c.env.DB.prepare(`SELECT * FROM platform_rules ORDER BY rule_key ASC`).all();
  return c.json({ rules: rows.results ?? [] });
});

app.patch('/api/v1/ops/rules', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const body = (await c.req.json()) as { updates?: Array<{ ruleKey: string; ruleValueJson: string }> };
  if (!Array.isArray(body.updates) || body.updates.length === 0) {
    throw new AppHttpError(400, 'INVALID_RULES_UPDATE', 'Bad Request', 'updates array is required.');
  }
  const now = Date.now();
  await c.env.DB.batch(
    body.updates.map((u) =>
      c.env.DB.prepare(`UPDATE platform_rules SET rule_value_json = ?, updated_at = ? WHERE rule_key = ?`).bind(
        u.ruleValueJson,
        now,
        u.ruleKey,
      ),
    ),
  );
  await Promise.all([c.env.CACHE_KV.delete('rules:all'), c.env.CACHE_KV.delete('bootstrap:v1')]);
  return c.json({ updated: true });
});

app.get('/api/v1/ops/traces', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const rows = await c.env.DB.prepare(`SELECT * FROM trigger_execution_logs ORDER BY created_at DESC LIMIT 40`).all();
  return c.json({ traces: rows.results ?? [] });
});

app.get('/api/v1/ops/bypass-alerts', authGuardMiddleware, requireRole('OPS_ADMIN'), async (c) => {
  const rows = await c.env.DB.prepare(
    `SELECT id, name, zone_id, bypass_risk_score, bypass_flag_status, daily_order_count
     FROM vendors ORDER BY bypass_risk_score DESC LIMIT 25`,
  ).all();
  return c.json({ vendors: rows.results ?? [] });
});

// ---------------------------------------------------------------------------
// 8. CLOUDFLARE WORKERS AI — CONTEXT-AWARE HELP & SUPPORT CHATBOT
// ---------------------------------------------------------------------------
app.post('/api/v1/support/chat', authGuardMiddleware, rateLimitMiddleware(15, 'ai_chat'), async (c) => {
  const auth = c.get('auth')!;
  const body = (await c.req.json()) as { message?: string; activeOrderId?: string };
  const userMessage = String(body.message ?? '').trim().slice(0, 600);
  if (!userMessage) {
    throw new AppHttpError(400, 'EMPTY_MESSAGE', 'Bad Request', 'Message cannot be empty.');
  }

  const [wallet, latestOrder] = await Promise.all([
    c.env.DB.prepare(`SELECT balance_paise, chahcoins_balance, streak_count FROM wallets WHERE user_id = ?`)
      .bind(auth.sub)
      .first<{ balance_paise: number; chahcoins_balance: number; streak_count: number }>(),
    c.env.DB.prepare(
      `SELECT o.id, o.token_code, o.status, o.gross_paise, o.payment_method, v.name AS vendor_name
       FROM orders o JOIN vendors v ON v.id = o.vendor_id
       WHERE o.customer_id = ? ORDER BY o.created_at DESC LIMIT 1`,
    )
      .bind(auth.sub)
      .first<Record<string, unknown>>(),
  ]);

  const systemPrompt = [
    'You are ChahSamosa Support Assistant for an Indian hyperlocal Chai & Samosa counter-pickup app.',
    'Be concise (max 4 sentences), warm, and practical in English or light Hinglish if user writes Hinglish.',
    `User: ${auth.name} | ChahWallet: ₹${((wallet?.balance_paise ?? 0) / 100).toFixed(2)} | ChahCoins: ${wallet?.chahcoins_balance ?? 0} | Streak: ${wallet?.streak_count ?? 0}.`,
    latestOrder
      ? `Latest order: Token #${latestOrder.token_code} at ${latestOrder.vendor_name}, status=${latestOrder.status}, gross=₹${(Number(latestOrder.gross_paise) / 100).toFixed(2)}.`
      : 'Latest order: none yet.',
    'Policy: Spilled chai or wrong item reported within 15 minutes gets an instant ChahWallet refund credit; ChahWallet gives 3% instant cashback + ₹0 gateway fee.',
  ].join('\n');

  const model = (c.env.DEFAULT_AI_MODEL || '@cf/meta/llama-3.1-8b-instruct-fast') as keyof AiModels;
  const aiResult = (await c.env.AI.run(model, {
    messages: [
      { role: 'system', content: systemPrompt },
      { role: 'user', content: userMessage },
    ],
    max_tokens: 220,
  })) as { response?: string };

  return c.json({
    reply: aiResult.response?.trim() || 'I am here to help with your ChahSamosa token, wallet, or tapri order.',
    model,
    timestamp: Date.now(),
  });
});

// ---------------------------------------------------------------------------
// 9. REAL-TIME DURABLE OBJECT WEBSOCKET ENDPOINT
// ---------------------------------------------------------------------------
app.get('/api/v1/ws/vendor/:vendorId', async (c) => {
  const vendorId = c.req.param('vendorId');
  const stub = c.env.VENDOR_BOARD_DO.get(c.env.VENDOR_BOARD_DO.idFromName(vendorId));
  return stub.fetch(c.req.raw);
});

export default {
  fetch: app.fetch,
  scheduled(event: ScheduledController, env: Env, ctx: ExecutionContext) {
    ctx.waitUntil(handleScheduledCron(event, env));
  },
};
