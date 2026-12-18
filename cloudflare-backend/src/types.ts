export interface Env {
  DB: D1Database;
  CACHE_KV: KVNamespace;
  VENDOR_BOARD_DO: DurableObjectNamespace;
  AI: Ai;
  ENVIRONMENT: string;
  DEFAULT_AI_MODEL: string;
  // Configured via `wrangler secret put` — never hardcoded
  JWT_SIGNING_SECRET: string;
  RAZORPAY_KEY_ID?: string;
  RAZORPAY_KEY_SECRET?: string;
  RAZORPAY_WEBHOOK_SECRET?: string;
  RAZORPAYX_ACCOUNT_NUMBER?: string;
  RESEND_API_KEY?: string;
  RESEND_FROM_EMAIL?: string;
  GOOGLE_WEB_CLIENT_ID?: string;
  // Primary SMS OTP (2Factor.in — instant API key + free starter OTP credits in India)
  TWO_FACTOR_API_KEY?: string;
  // Optional SMS fallback (Fast2SMS)
  SMS_API_KEY?: string;
  // Automated PAN + Aadhaar e-KYC (Cashfree Verification Suite)
  CASHFREE_VERIFY_CLIENT_ID?: string;
  CASHFREE_VERIFY_CLIENT_SECRET?: string;
  CASHFREE_VERIFY_BASE_URL?: string;
  // Free Transactional Email Primary (Brevo: 300 free emails/day = 9,000/month)
  BREVO_API_KEY?: string;
  BREVO_FROM_EMAIL?: string;
  // Pluggable 0% MDR UPI Intent Payment Gateways (PhonePe Business PG & Cashfree PG)
  PHONEPE_MERCHANT_ID?: string;
  PHONEPE_SALT_KEY?: string;
  PHONEPE_SALT_INDEX?: string;
  PHONEPE_BASE_URL?: string;
  CASHFREE_PG_APP_ID?: string;
  CASHFREE_PG_SECRET?: string;
  CASHFREE_PG_BASE_URL?: string;
  // Firebase Cloud Messaging (HTTP v1 Service Account JSON for app-closed background push)
  FIREBASE_SERVICE_ACCOUNT_JSON?: string;
}

export type AppRole = 'CUSTOMER' | 'VENDOR' | 'OPS_ADMIN';

export interface AuthClaims {
  sub: string; // immutable user_id
  sid: string; // session_id
  roles: AppRole[];
  email: string;
  name: string;
  iat: number;
  exp: number;
}

export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance: string;
  correlationId: string;
  code: string;
}

export class AppHttpError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    public readonly title: string,
    public readonly detail: string,
  ) {
    super(detail);
  }
}

export interface PipelineStepRow {
  id: string;
  trigger_code: string;
  service_code: string;
  handler_key: string;
  step_order: number;
  is_enabled: number;
  config_json: string;
  timeout_ms: number;
  max_retries: number;
  is_critical: number;
  supports_rollback: number;
}

export type TriggerSeverity = 'CRITICAL' | 'WARNING' | 'INFO';

export type TriggerExecutionState =
  | 'TO_BE_PROCESSED'
  | 'UNDER_PROCESSING'
  | 'WAITING'
  | 'PROCESSED'
  | 'ROLLED_BACK'
  | 'FAILED';

export interface StepTrace {
  serviceCode: string;
  handlerKey: string;
  stepOrder: number;
  status: 'SUCCESS' | 'SKIPPED' | 'FAILED' | 'ROLLED_BACK';
  durationMs: number;
  attempts: number;
  message?: string;
}

export interface PipelineContext {
  env: Env;
  executionCtx: Pick<ExecutionContext, 'waitUntil'>;
  execId: string;
  triggerCode: string;
  idempotencyKey: string;
  userId: string;
  userEmail: string;
  userName: string;
  roles: AppRole[];
  payload: Record<string, unknown>;
  rules: Record<string, string>;
  state: Record<string, unknown>;
  retryCount?: number;
  maxRetries?: number;
  allowDeferredRetry?: boolean;
  isManualReplay?: boolean;
}

export interface EodVendorOutcome {
  vendorId: string;
  vendorName: string;
  netPayoutPaise: number;
  orderCount: number;
  outcome: 'SETTLED' | 'SKIPPED_KYC' | 'SKIPPED_NO_ROUTE' | 'FAILED_API';
  reason: string;
  transferId?: string | null;
  batchId?: string | null;
}

export interface EodRunSummary {
  runId: string;
  settlementDate: string;
  triggerMode: 'CRON' | 'MANUAL';
  triggeredBy: string;
  status: 'SUCCESS' | 'PARTIAL' | 'NO_ELIGIBLE' | 'FAILED' | 'LOCKED';
  settledCount: number;
  skippedKycCount: number;
  skippedNoRouteCount: number;
  failedApiCount: number;
  totalSettledPaise: number;
  outcomes: EodVendorOutcome[];
  createdAt: number;
}
