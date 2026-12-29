import type { Env } from "./types";

export async function sendPasswordResetEmail(
  env: Env,
  toEmail: string,
  code: string,
  fetchFn: typeof fetch = fetch
): Promise<{ sent: boolean; reason?: string }> {
  if (!env.RESEND_API_KEY) {
    return { sent: false, reason: "RESEND_API_KEY not configured" };
  }
  const from = env.RESEND_FROM || "Galaw <onboarding@resend.dev>";
  const res = await fetchFn("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.RESEND_API_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from,
      to: [toEmail],
      subject: "Galaw Password Reset Code",
      html: `<p>Your Galaw password reset code is <strong>${code}</strong>. It expires in 15 minutes.</p>`,
    }),
  });
  if (!res.ok) {
    return { sent: false, reason: `Resend HTTP ${res.status}` };
  }
  return { sent: true };
}
