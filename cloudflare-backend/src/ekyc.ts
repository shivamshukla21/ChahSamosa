import { sha256Hex } from './crypto';
import { AppHttpError, type Env } from './types';

const PAN_REGEX = /^[A-Z]{5}[0-9]{4}[A-Z]$/;
const AADHAAR_REGEX = /^\d{12}$/;
const IFSC_REGEX = /^[A-Z]{4}0[A-Z0-9]{6}$/;

function getCashfreeConfig(env: Env): { clientId: string; clientSecret: string; baseUrl: string } {
  const clientId = env.CASHFREE_VERIFY_CLIENT_ID?.trim();
  const clientSecret = env.CASHFREE_VERIFY_CLIENT_SECRET?.trim();
  if (!clientId || !clientSecret) {
    throw new AppHttpError(
      503,
      'EKYC_PROVIDER_UNCONFIGURED',
      'Automated e-KYC Provider Not Configured',
      'Set CASHFREE_VERIFY_CLIENT_ID and CASHFREE_VERIFY_CLIENT_SECRET in Cloudflare Worker Secrets to run automated PAN & Aadhaar OTP verification.',
    );
  }
  const baseUrl = (env.CASHFREE_VERIFY_BASE_URL?.trim() || 'https://api.cashfree.com/verification').replace(/\/+$/, '');
  return { clientId, clientSecret, baseUrl };
}

export function maskPan(pan: string): string {
  const clean = pan.trim().toUpperCase();
  return `${clean.slice(0, 2)}XXXXX${clean.slice(7)}`;
}

export function maskAadhaar(aadhaar: string): string {
  const clean = aadhaar.replace(/\D/g, '');
  return `XXXX-XXXX-${clean.slice(-4)}`;
}

export function validateIfsc(ifsc: string): string {
  const clean = ifsc.trim().toUpperCase();
  if (!IFSC_REGEX.test(clean)) {
    throw new AppHttpError(400, 'INVALID_IFSC', 'Invalid IFSC Code', 'Enter a valid 11-character IFSC code (e.g., HDFC0001234).');
  }
  return clean;
}

export async function verifyPanAutomated(
  env: Env,
  rawPan: string,
  declaredName: string,
): Promise<{ panMasked: string; panHash: string; registeredName: string; panType: string }> {
  const pan = rawPan.trim().toUpperCase();
  if (!PAN_REGEX.test(pan)) {
    throw new AppHttpError(400, 'INVALID_PAN_FORMAT', 'Invalid PAN Number', 'Enter a valid 10-character PAN (e.g., ABCDE1234F).');
  }

  const { clientId, clientSecret, baseUrl } = getCashfreeConfig(env);
  const resp = await fetch(`${baseUrl}/pan`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-client-id': clientId,
      'x-client-secret': clientSecret,
      'x-api-version': '2023-12-18',
    },
    body: JSON.stringify({
      pan,
      name: declaredName.trim().slice(0, 100),
    }),
  });

  const data = (await resp.json().catch(() => ({}))) as {
    valid?: boolean;
    registered_name?: string;
    name_provided?: string;
    type?: string;
    message?: string;
  };

  if (!resp.ok || data.valid !== true) {
    throw new AppHttpError(
      400,
      'PAN_VERIFICATION_FAILED',
      'PAN Verification Failed',
      data.message || 'PAN could not be verified with NSDL/Income Tax records. Check the PAN number and try again.',
    );
  }

  return {
    panMasked: maskPan(pan),
    panHash: await sha256Hex(`pan:${pan}:${env.JWT_SIGNING_SECRET}`),
    registeredName: (data.registered_name || declaredName).trim().slice(0, 100),
    panType: data.type || 'Individual',
  };
}

export async function sendAadhaarOtpAutomated(
  env: Env,
  rawAadhaar: string,
): Promise<{ refId: string; aadhaarMasked: string; message: string }> {
  const aadhaar = rawAadhaar.replace(/\D/g, '');
  if (!AADHAAR_REGEX.test(aadhaar)) {
    throw new AppHttpError(400, 'INVALID_AADHAAR_FORMAT', 'Invalid Aadhaar Number', 'Enter a valid 12-digit Aadhaar number.');
  }

  const { clientId, clientSecret, baseUrl } = getCashfreeConfig(env);
  const resp = await fetch(`${baseUrl}/offline-aadhaar/otp`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-client-id': clientId,
      'x-client-secret': clientSecret,
      'x-api-version': '2023-12-18',
    },
    body: JSON.stringify({ aadhaar_number: aadhaar }),
  });

  const data = (await resp.json().catch(() => ({}))) as {
    ref_id?: string | number;
    status?: string;
    message?: string;
  };

  if (!resp.ok || !data.ref_id) {
    throw new AppHttpError(
      400,
      'AADHAAR_OTP_SEND_FAILED',
      'Aadhaar OTP Failed',
      data.message || 'Could not trigger UIDAI Aadhaar OTP. Verify the Aadhaar number has a linked mobile.',
    );
  }

  // UIDAI compliance: raw 12-digit Aadhaar is NEVER returned or stored anywhere
  return {
    refId: String(data.ref_id),
    aadhaarMasked: maskAadhaar(aadhaar),
    message: data.message || '6-digit UIDAI OTP sent to your Aadhaar-linked mobile number.',
  };
}

export async function verifyAadhaarOtpAutomated(
  env: Env,
  refId: string,
  rawOtp: string,
): Promise<{ verifiedName: string }> {
  const otp = rawOtp.replace(/\D/g, '');
  if (!/^\d{6}$/.test(otp)) {
    throw new AppHttpError(400, 'INVALID_AADHAAR_OTP', 'Invalid OTP', 'Enter the 6-digit OTP received on your Aadhaar-linked mobile.');
  }
  if (!refId.trim()) {
    throw new AppHttpError(400, 'MISSING_AADHAAR_REF', 'Request OTP First', 'Request an Aadhaar OTP before verifying.');
  }

  const { clientId, clientSecret, baseUrl } = getCashfreeConfig(env);
  const resp = await fetch(`${baseUrl}/offline-aadhaar/verify`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-client-id': clientId,
      'x-client-secret': clientSecret,
      'x-api-version': '2023-12-18',
    },
    body: JSON.stringify({
      ref_id: refId.trim(),
      otp,
    }),
  });

  const data = (await resp.json().catch(() => ({}))) as {
    status?: string;
    name?: string;
    message?: string;
  };

  if (!resp.ok || String(data.status ?? '').toUpperCase() !== 'VALID') {
    throw new AppHttpError(
      400,
      'AADHAAR_OTP_VERIFY_FAILED',
      'Aadhaar Verification Failed',
      data.message || 'Aadhaar OTP verification failed or expired. Please try again.',
    );
  }

  return {
    verifiedName: (data.name || '').trim().slice(0, 100),
  };
}
