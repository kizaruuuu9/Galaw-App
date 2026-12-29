import { hmacHex, randomHex, signJwt, verifyClientKey, hashClientKey } from "./crypto";
import { sendPasswordResetEmail } from "./resend";
import type { Env } from "./types";

const REFRESH_TTL_SEC = 30 * 24 * 60 * 60;
const RESET_TTL_SEC = 15 * 60;
const RATE_LIMIT_TTL_SEC = 15 * 60;
const MAX_LOGIN_ATTEMPTS = 10;

interface UserRow {
  id: string;
  email: string;
  password_hash: string;
  salt: string;
}

export function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    },
  });
}

function normalizeEmail(raw: unknown): string {
  return typeof raw === "string" ? raw.trim().toLowerCase() : "";
}

function isValidClientKey(raw: unknown): raw is string {
  return typeof raw === "string" && raw.length >= 16;
}

async function issueTokens(env: Env, userId: string, email: string) {
  const accessToken = await signJwt({ sub: userId, email }, env.JWT_SECRET, 900);
  const refreshToken = randomHex(32);
  const refreshHash = await hmacHex(env.SALT_SECRET, refreshToken);
  await env.KV_AUTH.put(
    `refresh:${refreshHash}`,
    JSON.stringify({ userId, email }),
    { expirationTtl: REFRESH_TTL_SEC }
  );
  return { accessToken, refreshToken, userId, email };
}

export async function handleRegister(request: Request, env: Env): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const email = normalizeEmail(body?.email);
  const clientKey = body?.clientKey;
  if (!email.includes("@") || !isValidClientKey(clientKey)) {
    return jsonResponse({ error: "Invalid email or clientKey" }, 400);
  }

  const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ? LIMIT 1")
    .bind(email)
    .first<{ id: string }>();
  if (existing) {
    return jsonResponse({ error: "Email already registered" }, 409);
  }

  const userId = crypto.randomUUID();
  const salt = randomHex(16);
  const passwordHash = await hashClientKey(clientKey, salt, env.PEPPER);
  const now = Date.now();

  await env.DB.prepare(
    "INSERT INTO users (id, email, password_hash, salt, created_at_ms, updated_at_ms) VALUES (?, ?, ?, ?, ?, ?)"
  )
    .bind(userId, email, passwordHash, salt, now, now)
    .run();

  const tokens = await issueTokens(env, userId, email);
  return jsonResponse(tokens, 201);
}

export async function handleLogin(request: Request, env: Env): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const email = normalizeEmail(body?.email);
  const clientKey = body?.clientKey;
  if (!email.includes("@") || !isValidClientKey(clientKey)) {
    return jsonResponse({ error: "Invalid credentials" }, 400);
  }

  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  const rateKey = `rl:${await hmacHex(env.SALT_SECRET, `${ip}:${email}`)}`;
  const attemptsRaw = await env.KV_AUTH.get(rateKey);
  const attempts = attemptsRaw ? parseInt(attemptsRaw, 10) : 0;
  if (attempts >= MAX_LOGIN_ATTEMPTS) {
    return jsonResponse({ error: "Too many login attempts. Try again later." }, 429);
  }

  const user = await env.DB.prepare(
    "SELECT id, email, password_hash, salt FROM users WHERE email = ? LIMIT 1"
  )
    .bind(email)
    .first<UserRow>();

  if (!user || !(await verifyClientKey(clientKey, user.salt, env.PEPPER, user.password_hash))) {
    await env.KV_AUTH.put(rateKey, String(attempts + 1), { expirationTtl: RATE_LIMIT_TTL_SEC });
    return jsonResponse({ error: "Invalid email or password" }, 401);
  }

  await env.KV_AUTH.delete(rateKey);
  const tokens = await issueTokens(env, user.id, user.email);
  return jsonResponse(tokens, 200);
}

export async function handleRefresh(request: Request, env: Env): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const refreshToken = typeof body?.refreshToken === "string" ? body.refreshToken : "";
  if (!refreshToken) {
    return jsonResponse({ error: "Missing refreshToken" }, 400);
  }

  const refreshHash = await hmacHex(env.SALT_SECRET, refreshToken);
  const stored = await env.KV_AUTH.get(`refresh:${refreshHash}`);
  if (!stored) {
    return jsonResponse({ error: "Invalid or expired refresh token" }, 401);
  }
  await env.KV_AUTH.delete(`refresh:${refreshHash}`);
  const parsed = JSON.parse(stored) as { userId: string; email: string };
  const tokens = await issueTokens(env, parsed.userId, parsed.email);
  return jsonResponse(tokens, 200);
}

export async function handleLogout(request: Request, env: Env): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const refreshToken = typeof body?.refreshToken === "string" ? body.refreshToken : "";
  if (refreshToken) {
    const refreshHash = await hmacHex(env.SALT_SECRET, refreshToken);
    await env.KV_AUTH.delete(`refresh:${refreshHash}`);
  }
  return jsonResponse({ ok: true }, 200);
}

export async function handleForgotPassword(
  request: Request,
  env: Env,
  fetchFn: typeof fetch = fetch
): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const email = normalizeEmail(body?.email);
  if (!email.includes("@")) {
    return jsonResponse({ error: "Invalid email" }, 400);
  }

  const user = await env.DB.prepare("SELECT id FROM users WHERE email = ? LIMIT 1")
    .bind(email)
    .first<{ id: string }>();

  if (user) {
    const num = (crypto.getRandomValues(new Uint32Array(1))[0] % 900000) + 100000;
    const code = String(num);
    const codeHash = await hmacHex(env.SALT_SECRET, `${email}:${code}`);
    await env.KV_AUTH.put(
      `reset:${email}`,
      JSON.stringify({ userId: user.id, codeHash }),
      { expirationTtl: RESET_TTL_SEC }
    );
    await sendPasswordResetEmail(env, email, code, fetchFn);
  }

  return jsonResponse({ ok: true }, 200);
}

export async function handleResetPassword(request: Request, env: Env): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const email = normalizeEmail(body?.email);
  const code = typeof body?.code === "string" ? body.code.trim() : "";
  const newClientKey = body?.newClientKey;

  if (!email.includes("@") || code.length !== 6 || !isValidClientKey(newClientKey)) {
    return jsonResponse({ error: "Invalid reset payload" }, 400);
  }

  const stored = await env.KV_AUTH.get(`reset:${email}`);
  if (!stored) {
    return jsonResponse({ error: "Invalid or expired reset code" }, 400);
  }
  const parsed = JSON.parse(stored) as { userId: string; codeHash: string };
  const providedHash = await hmacHex(env.SALT_SECRET, `${email}:${code}`);
  if (providedHash !== parsed.codeHash) {
    return jsonResponse({ error: "Invalid or expired reset code" }, 400);
  }

  const newSalt = randomHex(16);
  const newHash = await hashClientKey(newClientKey, newSalt, env.PEPPER);
  await env.DB.prepare(
    "UPDATE users SET password_hash = ?, salt = ?, updated_at_ms = ? WHERE id = ?"
  )
    .bind(newHash, newSalt, Date.now(), parsed.userId)
    .run();

  await env.KV_AUTH.delete(`reset:${email}`);
  return jsonResponse({ ok: true }, 200);
}

export async function handleGoogleAuth(
  request: Request,
  env: Env,
  fetchFn: typeof fetch = fetch
): Promise<Response> {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
  const idToken = typeof body?.idToken === "string" ? body.idToken.trim() : "";
  const mode = typeof body?.mode === "string" ? body.mode.trim().toLowerCase() : "";
  if (!idToken) {
    return jsonResponse({ error: "Missing Google ID token" }, 400);
  }

  const verifyRes = await fetchFn(
    `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`
  );
  if (!verifyRes.ok) {
    return jsonResponse({ error: "Google token verification failed" }, 401);
  }

  const tokenInfo = (await verifyRes.json().catch(() => null)) as Record<string, unknown> | null;
  const email = normalizeEmail(tokenInfo?.email);
  const emailVerified = tokenInfo?.email_verified === true || tokenInfo?.email_verified === "true";
  const aud = typeof tokenInfo?.aud === "string" ? tokenInfo.aud : "";
  const expSec = Number(tokenInfo?.exp ?? 0);

  if (!email.includes("@") || !emailVerified || (expSec > 0 && expSec * 1000 < Date.now())) {
    return jsonResponse({ error: "Invalid or unverified Google account" }, 401);
  }
  if (env.GOOGLE_CLIENT_ID && aud !== env.GOOGLE_CLIENT_ID) {
    return jsonResponse({ error: "Google client mismatch" }, 401);
  }

  const existing = await env.DB.prepare("SELECT id, email FROM users WHERE email = ? LIMIT 1")
    .bind(email)
    .first<{ id: string; email: string }>();

  if (mode === "login" && !existing) {
    return jsonResponse({ error: "No account is registered for that Google email. Please create an account first." }, 404);
  }
  if (mode === "register" && existing) {
    return jsonResponse({ error: "An account already exists with this Google email. Please sign in instead." }, 409);
  }

  let userId = existing?.id;
  if (!userId) {
    userId = crypto.randomUUID();
    const salt = randomHex(16);
    const randomSecret = randomHex(32);
    const passwordHash = await hashClientKey(randomSecret, salt, env.PEPPER);
    const now = Date.now();
    await env.DB.prepare(
      "INSERT INTO users (id, email, password_hash, salt, created_at_ms, updated_at_ms) VALUES (?, ?, ?, ?, ?, ?)"
    )
      .bind(userId, email, passwordHash, salt, now, now)
      .run();
  }

  const tokens = await issueTokens(env, userId, email);
  return jsonResponse(tokens, 200);
}
