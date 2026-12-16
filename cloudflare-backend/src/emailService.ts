import type { Env } from './types';

export interface EmailSendResult {
  sent: boolean;
  provider: 'BREVO' | 'RESEND' | 'NONE';
  error?: string;
}

/**
 * Dual-provider zero-cost transactional email sender.
 * Priority:
 *  1) Brevo (300 free emails/day = 9,000/month — requires BREVO_API_KEY + BREVO_FROM_EMAIL)
 *  2) Resend (100 free emails/day = 3,000/month — requires RESEND_API_KEY + RESEND_FROM_EMAIL)
 */
export async function sendTransactionalEmail(
  env: Env,
  params: {
    toEmail: string;
    toName?: string;
    subject: string;
    html: string;
  },
): Promise<EmailSendResult> {
  const toEmail = params.toEmail.trim().toLowerCase();
  if (!toEmail || !toEmail.includes('@')) {
    return { sent: false, provider: 'NONE', error: 'Invalid recipient email address.' };
  }

  // 1. Brevo Free Tier (300/day, works with verified sender email or domain)
  const brevoKey = env.BREVO_API_KEY?.trim();
  if (brevoKey) {
    const senderRaw = env.BREVO_FROM_EMAIL?.trim() || env.RESEND_FROM_EMAIL?.trim() || 'receipts@chahsamosa.in';
    const senderMatch = senderRaw.match(/<([^>]+)>/);
    const senderEmail = senderMatch ? senderMatch[1].trim() : senderRaw;
    const senderName = senderMatch ? senderRaw.replace(/<[^>]+>/, '').trim() || 'ChahSamosa' : 'ChahSamosa';

    const resp = await fetch('https://api.brevo.com/v3/smtp/email', {
      method: 'POST',
      headers: {
        'api-key': brevoKey,
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({
        sender: { name: senderName, email: senderEmail },
        to: [{ email: toEmail, name: params.toName || 'ChahSamosa Member' }],
        subject: params.subject,
        htmlContent: params.html,
      }),
    }).catch(() => null);

    if (resp?.ok) {
      return { sent: true, provider: 'BREVO' };
    }
    const errText = await resp?.text().catch(() => '') ?? '';
    // Fall through to Resend if configured; otherwise return Brevo error
    if (!env.RESEND_API_KEY?.trim()) {
      return { sent: false, provider: 'BREVO', error: errText.slice(0, 180) || 'Brevo email API failed.' };
    }
  }

  // 2. Resend Free Tier (100/day = 3,000/month)
  const resendKey = env.RESEND_API_KEY?.trim();
  if (resendKey) {
    const resp = await fetch('https://api.resend.com/emails', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${resendKey}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from: env.RESEND_FROM_EMAIL?.trim() || 'ChahSamosa <onboarding@resend.dev>',
        to: [toEmail],
        subject: params.subject,
        html: params.html,
      }),
    }).catch(() => null);

    if (resp?.ok) {
      return { sent: true, provider: 'RESEND' };
    }
    const errText = await resp?.text().catch(() => '') ?? '';
    if (errText.includes('testing emails to your own email address') || errText.includes('verify a domain')) {
      return {
        sent: false,
        provider: 'RESEND',
        error:
          'Email sender is in Resend test mode (owner email only). Set free BREVO_API_KEY + BREVO_FROM_EMAIL (300/day to any email, no domain needed) in Cloudflare Secrets, or verify your domain in Resend.',
      };
    }
    return { sent: false, provider: 'RESEND', error: errText.slice(0, 180) || 'Resend email API failed.' };
  }

  return {
    sent: false,
    provider: 'NONE',
    error: 'Set BREVO_API_KEY (300/day free) or RESEND_API_KEY (100/day free) in Cloudflare Worker Secrets.',
  };
}
