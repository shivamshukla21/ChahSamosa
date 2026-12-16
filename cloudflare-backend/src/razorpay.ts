import { AppHttpError, type Env } from './types';

function requireRazorpayAuthHeader(env: Env): { keyId: string; authHeader: string } {
  const keyId = env.RAZORPAY_KEY_ID?.trim();
  const keySecret = env.RAZORPAY_KEY_SECRET?.trim();
  if (!keyId || !keySecret) {
    throw new AppHttpError(
      503,
      'RAZORPAY_UNCONFIGURED',
      'Payment Gateway Not Configured',
      'Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in Cloudflare Worker Secrets.',
    );
  }
  return {
    keyId,
    authHeader: `Basic ${btoa(`${keyId}:${keySecret}`)}`,
  };
}

export interface RazorpayOrderCreateParams {
  amountPaise: number;
  receipt: string;
  notes?: Record<string, string>;
  routeTransfer?: {
    vendorAccountId: string;
    vendorTransferPaise: number;
    vendorId: string;
    onHold?: boolean;
  };
}

export function isValidRazorpayRouteAccountId(accountId?: string | null): boolean {
  return /^acc_[A-Za-z0-9]{14}$/.test(String(accountId ?? '').trim());
}

export async function createRazorpayOrderWithRoute(
  env: Env,
  params: RazorpayOrderCreateParams,
): Promise<{ razorpayOrderId: string; keyId: string; routeSplitAttached: boolean }> {
  const { keyId, authHeader } = requireRazorpayAuthHeader(env);
  const bodyPayload: Record<string, unknown> = {
    amount: params.amountPaise,
    currency: 'INR',
    receipt: params.receipt.slice(0, 40),
    notes: params.notes ?? {},
  };

  let routeSplitAttached = false;
  const routeAccId = params.routeTransfer?.vendorAccountId?.trim() ?? '';
  if (
    params.routeTransfer &&
    isValidRazorpayRouteAccountId(routeAccId) &&
    params.routeTransfer.vendorTransferPaise > 0 &&
    params.routeTransfer.vendorTransferPaise <= params.amountPaise
  ) {
    bodyPayload.transfers = [
      {
        account: routeAccId,
        amount: params.routeTransfer.vendorTransferPaise,
        currency: 'INR',
        on_hold: params.routeTransfer.onHold ? 1 : 0,
        notes: {
          vendor_id: params.routeTransfer.vendorId,
          source: 'chahsamosa_route_split',
        },
      },
    ];
    routeSplitAttached = true;
  }

  const rzpResp = await fetch('https://api.razorpay.com/v1/orders', {
    method: 'POST',
    headers: {
      Authorization: authHeader,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(bodyPayload),
  });

  if (!rzpResp.ok) {
    const errText = await rzpResp.text().catch(() => '');
    throw new AppHttpError(
      502,
      'RAZORPAY_UPSTREAM_ERROR',
      'Payment Gateway Error',
      `Could not create Razorpay order${errText ? `: ${errText.slice(0, 140)}` : '.'}`,
    );
  }

  const rzpData = (await rzpResp.json()) as { id?: string };
  if (!rzpData.id) {
    throw new AppHttpError(502, 'RAZORPAY_EMPTY_ORDER', 'Payment Gateway Error', 'Razorpay did not return an order ID.');
  }

  return {
    razorpayOrderId: rzpData.id,
    keyId,
    routeSplitAttached,
  };
}

/**
 * Executes a real Razorpay Route transfer to a vendor's linked account (acc_...)
 * for nightly EOD settlements of any remaining balance (e.g. promo/ChahPass subsidy).
 */
export async function executeRazorpayRouteTransfer(
  env: Env,
  vendorAccountId: string,
  amountPaise: number,
  notes: Record<string, string>,
): Promise<{ transferId: string } | null> {
  const cleanAccId = vendorAccountId.trim();
  if (!env.RAZORPAY_KEY_ID || !env.RAZORPAY_KEY_SECRET || !isValidRazorpayRouteAccountId(cleanAccId) || amountPaise <= 0) {
    return null;
  }
  const { authHeader } = requireRazorpayAuthHeader(env);
  const resp = await fetch('https://api.razorpay.com/v1/transfers', {
    method: 'POST',
    headers: {
      Authorization: authHeader,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      account: vendorAccountId,
      amount: amountPaise,
      currency: 'INR',
      notes,
    }),
  });
  if (!resp.ok) {
    return null;
  }
  const data = (await resp.json()) as { id?: string };
  return data.id ? { transferId: data.id } : null;
}

interface RazorpayPaymentEntity {
  id?: string;
  amount?: number;
  amount_refunded?: number;
  currency?: string;
  status?: string;
}

/**
 * Ensures a verified Razorpay Checkout payment is captured (not stuck in 'authorized' state).
 * Safe & idempotent: no-ops if already captured or refunded.
 */
export async function ensureRazorpayPaymentCaptured(
  env: Env,
  razorpayPaymentId: string,
): Promise<RazorpayPaymentEntity | null> {
  if (!env.RAZORPAY_KEY_ID || !env.RAZORPAY_KEY_SECRET || !razorpayPaymentId.trim()) {
    return null;
  }
  const { authHeader } = requireRazorpayAuthHeader(env);
  const fetchResp = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(razorpayPaymentId)}`, {
    method: 'GET',
    headers: { Authorization: authHeader },
  });
  if (!fetchResp.ok) return null;

  const payment = (await fetchResp.json().catch(() => null)) as RazorpayPaymentEntity | null;
  if (!payment) return null;

  if (payment.status === 'authorized' && Number(payment.amount ?? 0) > 0) {
    const capResp = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(razorpayPaymentId)}/capture`, {
      method: 'POST',
      headers: {
        Authorization: authHeader,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        amount: Number(payment.amount),
        currency: payment.currency || 'INR',
      }),
    });
    if (capResp.ok) {
      return ((await capResp.json().catch(() => payment)) as RazorpayPaymentEntity) ?? payment;
    }
  }
  return payment;
}

export interface RazorpayOrderPaymentLookup {
  id: string;
  amount: number;
  status: string;
  vpa?: string;
}

/**
 * Queries Razorpay directly for payments made against a Razorpay Order ID.
 * Used by server-side checkout recovery so if a customer closes the app or presses Back
 * right after UPI payment succeeds, their order is still automatically created and shown!
 */
export async function fetchPaidRazorpayPaymentForOrder(
  env: Env,
  razorpayOrderId: string,
): Promise<RazorpayOrderPaymentLookup | null> {
  if (!env.RAZORPAY_KEY_ID || !env.RAZORPAY_KEY_SECRET || !razorpayOrderId.trim()) {
    return null;
  }
  const { authHeader } = requireRazorpayAuthHeader(env);
  const resp = await fetch(`https://api.razorpay.com/v1/orders/${encodeURIComponent(razorpayOrderId)}/payments`, {
    method: 'GET',
    headers: { Authorization: authHeader },
  });
  if (!resp.ok) return null;
  const data = (await resp.json().catch(() => null)) as {
    items?: Array<{ id?: string; amount?: number; status?: string; vpa?: string }>;
  } | null;
  const paid = (data?.items ?? []).find(
    (item) => item.id && (item.status === 'captured' || item.status === 'authorized'),
  );
  if (!paid?.id) return null;
  return {
    id: paid.id,
    amount: Number(paid.amount ?? 0),
    status: String(paid.status ?? ''),
    vpa: paid.vpa,
  };
}

/**
 * Triggers a capture-safe real Razorpay refund when a paid order is cancelled before serving.
 * Handles uncaptured ('authorized') payments, already-refunded payments, and exact remaining paise.
 */
export async function createRazorpayRefund(
  env: Env,
  razorpayPaymentId: string,
  amountPaise: number,
  reason: string,
): Promise<{ refundId: string; refundedPaise: number }> {
  const { authHeader } = requireRazorpayAuthHeader(env);

  // 1. Inspect current payment state on Razorpay & capture first if still 'authorized'
  const payment = await ensureRazorpayPaymentCaptured(env, razorpayPaymentId);
  const paymentStatus = String(payment?.status ?? '').toLowerCase();

  if (paymentStatus === 'refunded') {
    return {
      refundId: `rfnd_already_${razorpayPaymentId.slice(-8)}`,
      refundedPaise: Number(payment?.amount_refunded ?? amountPaise),
    };
  }

  let refundTargetPaise = Math.max(0, Math.floor(amountPaise));
  if (payment && Number(payment.amount ?? 0) > 0) {
    const remaining = Math.max(0, Number(payment.amount) - Number(payment.amount_refunded ?? 0));
    if (remaining <= 0) {
      return {
        refundId: `rfnd_already_${razorpayPaymentId.slice(-8)}`,
        refundedPaise: Number(payment.amount_refunded ?? amountPaise),
      };
    }
    refundTargetPaise = refundTargetPaise > 0 ? Math.min(refundTargetPaise, remaining) : remaining;
  }

  if (refundTargetPaise <= 0) {
    throw new AppHttpError(400, 'INVALID_REFUND_AMOUNT', 'Invalid Refund Amount', 'Nothing refundable remains on this payment.');
  }

  // 2. Execute refund without restrictive speed flags that can fail on certain Razorpay test methods
  const resp = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(razorpayPaymentId)}/refund`, {
    method: 'POST',
    headers: {
      Authorization: authHeader,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      amount: refundTargetPaise,
      notes: { reason: reason.slice(0, 120) },
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text().catch(() => '');
    throw new AppHttpError(
      502,
      'RAZORPAY_REFUND_FAILED',
      'Refund Failed',
      `Could not initiate Razorpay refund${errText ? `: ${errText.slice(0, 180)}` : '.'}`,
    );
  }
  const data = (await resp.json()) as { id?: string; amount?: number };
  return {
    refundId: data.id ?? `rfnd_${crypto.randomUUID().slice(0, 10)}`,
    refundedPaise: Number(data.amount ?? refundTargetPaise),
  };
}
