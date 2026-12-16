import { sha256Hex } from './crypto';
import {
  createRazorpayOrderWithRoute,
  createRazorpayRefund,
  fetchPaidRazorpayPaymentForOrder,
} from './razorpay';
import { AppHttpError, type Env } from './types';

export type PaymentProviderName = 'RAZORPAY_UPI_INTENT' | 'PHONEPE_UPI' | 'CASHFREE_UPI';

export interface UnifiedCheckoutCreateParams {
  provider: PaymentProviderName;
  amountPaise: number;
  merchantTxnId: string;
  userId: string;
  userPhone: string;
  userEmail: string;
  userName: string;
  receipt: string;
  callbackUrl: string;
  notes?: Record<string, string>;
  routeTransfer?: {
    vendorAccountId: string;
    vendorTransferPaise: number;
    vendorId: string;
    onHold?: boolean;
  };
}

export interface UnifiedCheckoutCreateResult {
  provider: PaymentProviderName;
  gatewayOrderId: string;
  razorpayKeyId: string;
  upiIntentUri: string | null;
  routeSplitAttached: boolean;
}

export interface UnifiedPaymentStatusResult {
  paid: boolean;
  paymentId: string | null;
  amountPaise: number;
  status: string;
  vpa?: string;
}

export function resolveActivePaymentProvider(env: Env, rules: Record<string, string>): PaymentProviderName {
  const configured = String(rules.active_payment_provider ?? 'RAZORPAY_UPI_INTENT').trim().toUpperCase();
  if (configured === 'PHONEPE_UPI' && env.PHONEPE_MERCHANT_ID?.trim() && env.PHONEPE_SALT_KEY?.trim()) {
    return 'PHONEPE_UPI';
  }
  if (configured === 'CASHFREE_UPI' && env.CASHFREE_PG_APP_ID?.trim() && env.CASHFREE_PG_SECRET?.trim()) {
    return 'CASHFREE_UPI';
  }
  return 'RAZORPAY_UPI_INTENT';
}

/**
 * Pluggable Payment Gateway Adapter:
 * - PHONEPE_UPI: PhonePe Business PG v1 UPI Intent (0% MDR on UPI) -> returns signed upi://pay?... URI
 * - CASHFREE_UPI: Cashfree PG UPI Intent (0% MDR on UPI) -> returns signed upi://pay?... URI
 * - RAZORPAY_UPI_INTENT: Razorpay Order with UPI-Intent-first Android Checkout
 */
export async function createUnifiedUpiCheckout(
  env: Env,
  params: UnifiedCheckoutCreateParams,
): Promise<UnifiedCheckoutCreateResult> {
  if (params.provider === 'PHONEPE_UPI') {
    const merchantId = env.PHONEPE_MERCHANT_ID?.trim() ?? '';
    const saltKey = env.PHONEPE_SALT_KEY?.trim() ?? '';
    const saltIndex = env.PHONEPE_SALT_INDEX?.trim() || '1';
    const baseUrl = (env.PHONEPE_BASE_URL?.trim() || 'https://api.phonepe.com/apis/hermes').replace(/\/+$/, '');

    const payloadObj = {
      merchantId,
      merchantTransactionId: params.merchantTxnId.slice(0, 35),
      merchantUserId: params.userId.slice(0, 35),
      amount: params.amountPaise,
      callbackUrl: params.callbackUrl,
      mobileNumber: params.userPhone.replace(/\D/g, '').slice(-10) || '9999999999',
      deviceContext: { deviceOS: 'ANDROID' },
      paymentInstrument: { type: 'UPI_INTENT' },
    };
    const base64Payload = btoa(JSON.stringify(payloadObj));
    const checksum = `${await sha256Hex(`${base64Payload}/pg/v1/pay${saltKey}`)}###${saltIndex}`;

    const resp = await fetch(`${baseUrl}/pg/v1/pay`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-VERIFY': checksum,
      },
      body: JSON.stringify({ request: base64Payload }),
    });

    const data = (await resp.json().catch(() => ({}))) as {
      success?: boolean;
      message?: string;
      data?: {
        merchantTransactionId?: string;
        instrumentResponse?: { intentUrl?: string };
      };
    };

    const intentUrl = data.data?.instrumentResponse?.intentUrl?.trim() || null;
    if (!resp.ok || !data.success || !intentUrl) {
      throw new AppHttpError(
        502,
        'PHONEPE_UPI_ERROR',
        'UPI Payment Gateway Error',
        data.message || 'Could not initiate PhonePe 0% MDR UPI Intent. Please retry.',
      );
    }

    return {
      provider: 'PHONEPE_UPI',
      gatewayOrderId: data.data?.merchantTransactionId || params.merchantTxnId,
      razorpayKeyId: '',
      upiIntentUri: intentUrl,
      routeSplitAttached: false,
    };
  }

  if (params.provider === 'CASHFREE_UPI') {
    const appId = env.CASHFREE_PG_APP_ID?.trim() ?? '';
    const secret = env.CASHFREE_PG_SECRET?.trim() ?? '';
    const baseUrl = (env.CASHFREE_PG_BASE_URL?.trim() || 'https://api.cashfree.com/pg').replace(/\/+$/, '');
    const amountRupees = Number((params.amountPaise / 100).toFixed(2));

    const orderResp = await fetch(`${baseUrl}/orders`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-client-id': appId,
        'x-client-secret': secret,
        'x-api-version': '2023-08-01',
      },
      body: JSON.stringify({
        order_id: params.merchantTxnId.slice(0, 42),
        order_amount: amountRupees,
        order_currency: 'INR',
        customer_details: {
          customer_id: params.userId.slice(0, 40),
          customer_name: params.userName.slice(0, 60) || 'ChahSamosa Customer',
          customer_email: params.userEmail || 'customer@chahsamosa.in',
          customer_phone: params.userPhone.replace(/\D/g, '').slice(-10) || '9999999999',
        },
        order_meta: {
          notify_url: params.callbackUrl,
          payment_methods: 'upi',
        },
      }),
    });

    const orderData = (await orderResp.json().catch(() => ({}))) as {
      cf_order_id?: string;
      order_id?: string;
      payment_session_id?: string;
      message?: string;
    };
    if (!orderResp.ok || !orderData.payment_session_id) {
      throw new AppHttpError(
        502,
        'CASHFREE_ORDER_ERROR',
        'UPI Payment Gateway Error',
        orderData.message || 'Could not create Cashfree 0% MDR UPI order.',
      );
    }

    // Request direct UPI Intent deep-link URI (opens GPay/PhonePe/Paytm chooser directly)
    const sessionResp = await fetch(`${baseUrl}/orders/sessions`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-api-version': '2023-08-01',
      },
      body: JSON.stringify({
        payment_session_id: orderData.payment_session_id,
        payment_method: {
          upi: {
            channel: 'link',
          },
        },
      }),
    });

    const sessionData = (await sessionResp.json().catch(() => ({}))) as {
      data?: {
        payload?: {
          default?: string;
          gpay?: string;
          phonepe?: string;
          paytm?: string;
          bhim?: string;
        };
      };
      message?: string;
    };

    const intentUrl =
      sessionData.data?.payload?.default ||
      sessionData.data?.payload?.bhim ||
      sessionData.data?.payload?.gpay ||
      null;

    if (!sessionResp.ok || !intentUrl) {
      throw new AppHttpError(
        502,
        'CASHFREE_INTENT_ERROR',
        'UPI Intent Error',
        sessionData.message || 'Could not generate Cashfree UPI Intent link.',
      );
    }

    return {
      provider: 'CASHFREE_UPI',
      gatewayOrderId: orderData.order_id || params.merchantTxnId,
      razorpayKeyId: '',
      upiIntentUri: intentUrl,
      routeSplitAttached: false,
    };
  }

  // Default: Razorpay UPI-Intent-first Checkout
  const rzp = await createRazorpayOrderWithRoute(env, {
    amountPaise: params.amountPaise,
    receipt: params.receipt,
    notes: params.notes,
    routeTransfer: params.routeTransfer,
  });
  return {
    provider: 'RAZORPAY_UPI_INTENT',
    gatewayOrderId: rzp.razorpayOrderId,
    razorpayKeyId: rzp.keyId,
    upiIntentUri: null,
    routeSplitAttached: rzp.routeSplitAttached,
  };
}

export async function verifyUnifiedPaymentStatus(
  env: Env,
  provider: PaymentProviderName,
  gatewayOrderId: string,
): Promise<UnifiedPaymentStatusResult> {
  if (provider === 'PHONEPE_UPI') {
    const merchantId = env.PHONEPE_MERCHANT_ID?.trim() ?? '';
    const saltKey = env.PHONEPE_SALT_KEY?.trim() ?? '';
    const saltIndex = env.PHONEPE_SALT_INDEX?.trim() || '1';
    const baseUrl = (env.PHONEPE_BASE_URL?.trim() || 'https://api.phonepe.com/apis/hermes').replace(/\/+$/, '');
    if (!merchantId || !saltKey) return { paid: false, paymentId: null, amountPaise: 0, status: 'UNCONFIGURED' };

    const path = `/pg/v1/status/${merchantId}/${encodeURIComponent(gatewayOrderId)}`;
    const checksum = `${await sha256Hex(`${path}${saltKey}`)}###${saltIndex}`;
    const resp = await fetch(`${baseUrl}${path}`, {
      method: 'GET',
      headers: {
        'Content-Type': 'application/json',
        'X-VERIFY': checksum,
        'X-MERCHANT-ID': merchantId,
      },
    }).catch(() => null);
    if (!resp?.ok) return { paid: false, paymentId: null, amountPaise: 0, status: 'PENDING' };

    const data = (await resp.json().catch(() => ({}))) as {
      success?: boolean;
      code?: string;
      data?: { transactionId?: string; amount?: number; state?: string };
    };
    const isCompleted = data.success === true && (data.code === 'PAYMENT_SUCCESS' || data.data?.state === 'COMPLETED');
    return {
      paid: isCompleted,
      paymentId: data.data?.transactionId || gatewayOrderId,
      amountPaise: Number(data.data?.amount ?? 0),
      status: String(data.data?.state ?? data.code ?? 'PENDING'),
    };
  }

  if (provider === 'CASHFREE_UPI') {
    const appId = env.CASHFREE_PG_APP_ID?.trim() ?? '';
    const secret = env.CASHFREE_PG_SECRET?.trim() ?? '';
    const baseUrl = (env.CASHFREE_PG_BASE_URL?.trim() || 'https://api.cashfree.com/pg').replace(/\/+$/, '');
    if (!appId || !secret) return { paid: false, paymentId: null, amountPaise: 0, status: 'UNCONFIGURED' };

    const resp = await fetch(`${baseUrl}/orders/${encodeURIComponent(gatewayOrderId)}/payments`, {
      method: 'GET',
      headers: {
        'x-client-id': appId,
        'x-client-secret': secret,
        'x-api-version': '2023-08-01',
      },
    }).catch(() => null);
    if (!resp?.ok) return { paid: false, paymentId: null, amountPaise: 0, status: 'PENDING' };

    const list = (await resp.json().catch(() => [])) as Array<{
      cf_payment_id?: string | number;
      payment_status?: string;
      payment_amount?: number;
    }>;
    const paid = Array.isArray(list) ? list.find((p) => String(p.payment_status ?? '').toUpperCase() === 'SUCCESS') : null;
    if (!paid) return { paid: false, paymentId: null, amountPaise: 0, status: 'PENDING' };
    return {
      paid: true,
      paymentId: String(paid.cf_payment_id ?? gatewayOrderId),
      amountPaise: Math.round(Number(paid.payment_amount ?? 0) * 100),
      status: 'SUCCESS',
    };
  }

  const rzp = await fetchPaidRazorpayPaymentForOrder(env, gatewayOrderId);
  if (!rzp) return { paid: false, paymentId: null, amountPaise: 0, status: 'PENDING' };
  return {
    paid: true,
    paymentId: rzp.id,
    amountPaise: rzp.amount,
    status: rzp.status,
    vpa: rzp.vpa,
  };
}

export async function createUnifiedRefund(
  env: Env,
  provider: PaymentProviderName,
  gatewayOrderId: string,
  paymentId: string,
  amountPaise: number,
  reason: string,
): Promise<{ refundId: string; refundedPaise: number }> {
  if (provider === 'CASHFREE_UPI') {
    const appId = env.CASHFREE_PG_APP_ID?.trim() ?? '';
    const secret = env.CASHFREE_PG_SECRET?.trim() ?? '';
    const baseUrl = (env.CASHFREE_PG_BASE_URL?.trim() || 'https://api.cashfree.com/pg').replace(/\/+$/, '');
    const refundId = `cf_rfnd_${crypto.randomUUID().slice(0, 12)}`;
    const resp = await fetch(`${baseUrl}/orders/${encodeURIComponent(gatewayOrderId)}/refunds`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-client-id': appId,
        'x-client-secret': secret,
        'x-api-version': '2023-08-01',
      },
      body: JSON.stringify({
        refund_id: refundId,
        refund_amount: Number((amountPaise / 100).toFixed(2)),
        refund_note: reason.slice(0, 120),
      }),
    });
    if (!resp.ok) {
      const errText = await resp.text().catch(() => '');
      throw new AppHttpError(502, 'CASHFREE_REFUND_FAILED', 'Refund Failed', errText.slice(0, 160) || 'Cashfree refund failed.');
    }
    return { refundId, refundedPaise: amountPaise };
  }

  if (provider === 'PHONEPE_UPI') {
    const merchantId = env.PHONEPE_MERCHANT_ID?.trim() ?? '';
    const saltKey = env.PHONEPE_SALT_KEY?.trim() ?? '';
    const saltIndex = env.PHONEPE_SALT_INDEX?.trim() || '1';
    const baseUrl = (env.PHONEPE_BASE_URL?.trim() || 'https://api.phonepe.com/apis/hermes').replace(/\/+$/, '');
    const refundTxnId = `RFND${crypto.randomUUID().replace(/-/g, '').slice(0, 20).toUpperCase()}`;
    const payloadObj = {
      merchantId,
      merchantTransactionId: refundTxnId,
      originalTransactionId: paymentId || gatewayOrderId,
      amount: amountPaise,
    };
    const b64 = btoa(JSON.stringify(payloadObj));
    const checksum = `${await sha256Hex(`${b64}/pg/v1/refund${saltKey}`)}###${saltIndex}`;
    const resp = await fetch(`${baseUrl}/pg/v1/refund`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-VERIFY': checksum },
      body: JSON.stringify({ request: b64 }),
    });
    if (!resp.ok) {
      const errText = await resp.text().catch(() => '');
      throw new AppHttpError(502, 'PHONEPE_REFUND_FAILED', 'Refund Failed', errText.slice(0, 160) || 'PhonePe refund failed.');
    }
    return { refundId: refundTxnId, refundedPaise: amountPaise };
  }

  return createRazorpayRefund(env, paymentId, amountPaise, reason);
}
