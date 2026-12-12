import type { Context, MiddlewareHandler } from 'hono';
import { verifyAccessJwt } from './crypto';
import { AppHttpError, type AppRole, type AuthClaims, type Env, type ProblemDetail } from './types';

export type AppContext = Context<{
  Bindings: Env;
  Variables: {
    correlationId: string;
    auth?: AuthClaims;
    idempotencyKey?: string;
  };
}>;

export const correlationIdMiddleware: MiddlewareHandler<{
  Bindings: Env;
  Variables: { correlationId: string };
}> = async (c, next) => {
  const incoming = c.req.header('X-Correlation-Id');
  const correlationId = incoming && incoming.length <= 64 ? incoming : crypto.randomUUID();
  c.set('correlationId', correlationId);
  await next();
  c.header('X-Correlation-Id', correlationId);
};

export function rateLimitMiddleware(limitPerMinute: number, bucketPrefix: string): MiddlewareHandler<{
  Bindings: Env;
  Variables: { correlationId: string; auth?: AuthClaims };
}> {
  return async (c, next) => {
    const ip = c.req.header('CF-Connecting-IP') ?? 'unknown';
    const userId = c.get('auth')?.sub;
    const subject = userId ?? ip;
    const windowMinute = Math.floor(Date.now() / 60_000);
    const kvKey = `rl:${bucketPrefix}:${subject}:${windowMinute}`;
    const currentRaw = await c.env.CACHE_KV.get(kvKey);
    const current = currentRaw ? parseInt(currentRaw, 10) : 0;

    if (current >= limitPerMinute) {
      throw new AppHttpError(
        429,
        'RATE_LIMIT_EXCEEDED',
        'Too Many Requests',
        `Rate limit of ${limitPerMinute} requests/minute exceeded. Please wait briefly and retry.`,
      );
    }

    c.executionCtx.waitUntil(
      c.env.CACHE_KV.put(kvKey, String(current + 1), { expirationTtl: 120 }),
    );
    await next();
  };
}

export const authGuardMiddleware: MiddlewareHandler<{
  Bindings: Env;
  Variables: { correlationId: string; auth?: AuthClaims };
}> = async (c, next) => {
  const header = c.req.header('Authorization') ?? '';
  if (!header.startsWith('Bearer ')) {
    throw new AppHttpError(401, 'AUTH_REQUIRED', 'Unauthorized', 'Missing Bearer access token.');
  }
  const token = header.slice(7).trim();
  const secret = c.env.JWT_SIGNING_SECRET;
  if (!secret) {
    throw new AppHttpError(500, 'SERVER_MISCONFIGURED', 'Configuration Error', 'JWT_SIGNING_SECRET is not set.');
  }
  const claims = await verifyAccessJwt(token, secret);
  if (!claims) {
    throw new AppHttpError(401, 'TOKEN_EXPIRED_OR_INVALID', 'Unauthorized', 'Access token is invalid or expired.');
  }

  // Sub-ms KV revocation deny-list check
  const revoked = await c.env.CACHE_KV.get(`revoked_sid:${claims.sid}`);
  if (revoked) {
    throw new AppHttpError(401, 'SESSION_REVOKED', 'Session Revoked', 'This device session was revoked. Please sign in again.');
  }

  c.set('auth', claims);
  await next();
};

export function requireRole(...allowedRoles: AppRole[]): MiddlewareHandler<{
  Bindings: Env;
  Variables: { correlationId: string; auth?: AuthClaims };
}> {
  return async (c, next) => {
    const auth = c.get('auth');
    if (!auth || !auth.roles.some((r) => allowedRoles.includes(r))) {
      throw new AppHttpError(
        403,
        'FORBIDDEN_ROLE',
        'Forbidden',
        `Access requires one of: ${allowedRoles.join(', ')}.`,
      );
    }
    await next();
  };
}

export const requireIdempotencyKey: MiddlewareHandler<{
  Bindings: Env;
  Variables: { correlationId: string; idempotencyKey?: string };
}> = async (c, next) => {
  const key = c.req.header('X-Idempotency-Key')?.trim();
  if (!key || key.length < 8 || key.length > 128) {
    throw new AppHttpError(
      400,
      'INVALID_IDEMPOTENCY_KEY',
      'Bad Request',
      'Header X-Idempotency-Key (8-128 chars) is required to protect against duplicate charges.',
    );
  }
  c.set('idempotencyKey', key);
  await next();
};

export function buildProblemResponse(c: AppContext, err: unknown): Response {
  const correlationId = c.get('correlationId') ?? crypto.randomUUID();
  let status = 500;
  let code = 'INTERNAL_ERROR';
  let title = 'Internal Server Error';
  let detail = 'An unexpected error occurred while processing your request.';

  if (err instanceof AppHttpError) {
    status = err.status;
    code = err.code;
    title = err.title;
    detail = err.detail;
  } else if (err instanceof SyntaxError) {
    status = 400;
    code = 'INVALID_JSON';
    title = 'Malformed JSON Body';
    detail = 'Request payload could not be parsed as valid JSON.';
  } else if (err instanceof Error) {
    detail = err.message;
  }

  const problem: ProblemDetail = {
    type: `https://chahsamosa.in/problems/${code.toLowerCase()}`,
    title,
    status,
    detail,
    instance: c.req.path,
    correlationId,
    code,
  };

  return new Response(JSON.stringify(problem), {
    status,
    headers: {
      'Content-Type': 'application/problem+json',
      'X-Correlation-Id': correlationId,
    },
  });
}
