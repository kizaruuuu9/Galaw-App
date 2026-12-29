import { jsonResponse } from "./auth";
import { hmacHex } from "./crypto";
import type { Env } from "./types";

const MAX_HISTORY_MESSAGES = 4;
const MAX_OUTPUT_TOKENS = 280;
const FAQ_CACHE_TTL_SEC = 7 * 24 * 60 * 60;
const COOLDOWN_MS = 3000;
const KV_MIN_TTL_SEC = 60;
const WINDOW_TTL_SEC = 15 * 60;
const WINDOW_MAX_REQUESTS = 20;
const GEMINI_ENDPOINT =
  "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

const SYSTEM_PROMPT = [
  "You are Galaw Assistant, the built-in helper for the Galaw workout tracking Android app.",
  "STRICT SCOPE RULE: You MUST ONLY answer questions about:",
  "1) Using the Galaw app (workouts, folders, sets, reps, RIR, kg/lbs unit settings, rest timer, progress indicators, calendar scheduling, account sign-in/sync).",
  "2) The user's own workout data and progress summary provided in the prompt (sessions, PRs, weights, reps, RIR, volume, consistency).",
  "OFF-TOPIC REFUSAL: If the user asks anything outside those two topics (general trivia, coding, news, math, unrelated general knowledge, generic lifestyle/diet plans not tied to Galaw or their data), politely decline in 1-2 sentences and state that you can only help with the Galaw app and their personal workout progress.",
  "PRIVACY & INFRASTRUCTURE RULE: Never mention Cloudflare, Workers, D1, KV, Room, SQLite, Gemini, API keys, model names, or backend URLs.",
  "STYLE: Keep answers concise, clear, and practical (under 110 words unless the user asks for details).",
].join("\n");

interface ChatMessageDto {
  role: "user" | "assistant";
  text: string;
}

interface AssistantRequestDto {
  message?: string;
  history?: ChatMessageDto[];
  workoutSummary?: string;
}

function normalizeQuestion(text: string): string {
  return text.trim().toLowerCase().replace(/\s+/g, " ");
}

function looksPersonalProgressQuery(normalizedMsg: string): boolean {
  return /\b(my|i|me|mine|session|sessions|progress|pr|prs|best|heaviest|volume|workout|workouts|last week|streak|bench|squat|deadlift|press|curl|extension|fly|raise)\b/.test(
    normalizedMsg
  );
}

function redactInfraTerms(text: string): string {
  return text
    .replace(/https?:\/\/[^\s)]+/gi, "[link]")
    .replace(/\b(cloudflare|workers?|d1|kv|sqlite|roomdatabase|gemini|generativelanguage)\b/gi, "Galaw service")
    .trim();
}

export async function handleAssistantChat(
  request: Request,
  env: Env,
  userId: string,
  fetchFn?: typeof fetch
): Promise<Response> {
  const body = (await request.json().catch(() => null)) as AssistantRequestDto | null;
  const rawMessage = typeof body?.message === "string" ? body.message.trim() : "";
  if (!rawMessage) {
    return jsonResponse({ error: "Please enter a question." }, 400);
  }
  const message = rawMessage.slice(0, 500);
  const normalized = normalizeQuestion(message);

  // Per-user cooldown check (KV requires expirationTtl >= 60s, so store epoch timestamp)
  const now = Date.now();
  const cooldownKey = `chatcd:${userId}`;
  const lastCooldownRaw = await env.KV_AUTH.get(cooldownKey);
  if (lastCooldownRaw && now - Number(lastCooldownRaw) < COOLDOWN_MS) {
    return jsonResponse(
      { error: "Please wait a few seconds before sending another message." },
      429
    );
  }

  // KV FAQ cache for repeated non-personal app-help questions
  const isPersonal = looksPersonalProgressQuery(normalized);
  let faqCacheKey: string | null = null;
  if (!isPersonal && (!Array.isArray(body?.history) || body.history.length === 0)) {
    const hash = await hmacHex(env.SALT_SECRET, `faq:${normalized}`);
    faqCacheKey = `chatfaq:${hash}`;
    const cached = await env.KV_AUTH.get(faqCacheKey);
    if (cached) {
      return jsonResponse({ reply: cached, cached: true }, 200);
    }
  }

  const windowKey = `chatwin:${userId}`;
  const countRaw = await env.KV_AUTH.get(windowKey);
  const count = countRaw ? parseInt(countRaw, 10) : 0;
  if (count >= WINDOW_MAX_REQUESTS) {
    return jsonResponse(
      { error: "Assistant rate limit reached. Please try again in a few minutes." },
      429
    );
  }

  await env.KV_AUTH.put(cooldownKey, String(now), { expirationTtl: KV_MIN_TTL_SEC });
  await env.KV_AUTH.put(windowKey, String(count + 1), { expirationTtl: WINDOW_TTL_SEC });

  if (!env.GEMINI_API_KEY) {
    return jsonResponse({ error: "Assistant service is not configured yet." }, 503);
  }

  const recentHistory = Array.isArray(body?.history)
    ? body.history.slice(-MAX_HISTORY_MESSAGES)
    : [];

  const contents: Array<{ role: "user" | "model"; parts: Array<{ text: string }> }> = [];
  for (const item of recentHistory) {
    if (!item || typeof item.text !== "string" || !item.text.trim()) {
      continue;
    }
    contents.push({
      role: item.role === "assistant" ? "model" : "user",
      parts: [{ text: item.text.trim().slice(0, 400) }],
    });
  }

  const summary =
    typeof body?.workoutSummary === "string" && body.workoutSummary.trim().length > 0
      ? body.workoutSummary.trim().slice(0, 1400)
      : "No recent workout sessions logged yet.";

  const userPrompt = isPersonal
    ? `User workout summary:\n${summary}\n\nUser question: ${message}`
    : `User question: ${message}\n\n(Reference summary if relevant:\n${summary})`;

  contents.push({
    role: "user",
    parts: [{ text: userPrompt }],
  });

  const payload = {
    systemInstruction: {
      parts: [{ text: SYSTEM_PROMPT }],
    },
    contents,
    generationConfig: {
      maxOutputTokens: MAX_OUTPUT_TOKENS,
      temperature: 0.25,
    },
  };

  let aiRes: Response;
  try {
    const reqInit: RequestInit = {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": env.GEMINI_API_KEY,
      },
      body: JSON.stringify(payload),
    };
    aiRes = fetchFn ? await fetchFn(GEMINI_ENDPOINT, reqInit) : await fetch(GEMINI_ENDPOINT, reqInit);
  } catch (err) {
    const detail = err instanceof Error ? redactInfraTerms(err.message) : "Network failure";
    return jsonResponse(
      { error: `Unable to reach assistant right now: ${detail}` },
      502
    );
  }

  if (aiRes.status === 429) {
    return jsonResponse(
      { error: "Assistant is temporarily busy. Please try again in a moment." },
      429
    );
  }

  if (!aiRes.ok) {
    const errJson = (await aiRes.json().catch(() => null)) as
      | { error?: { message?: string } }
      | null;
    const reason = errJson?.error?.message
      ? redactInfraTerms(errJson.error.message)
      : `Assistant error (HTTP ${aiRes.status})`;
    return jsonResponse({ error: reason }, 502);
  }

  const aiJson = (await aiRes.json().catch(() => null)) as {
    candidates?: Array<{
      content?: { parts?: Array<{ text?: string }> };
    }>;
  } | null;

  const rawReply = aiJson?.candidates?.[0]?.content?.parts?.[0]?.text?.trim() || "";
  if (!rawReply) {
    return jsonResponse(
      { error: "Assistant returned an empty response. Please try rephrasing." },
      502
    );
  }

  const safeReply = redactInfraTerms(rawReply);
  if (faqCacheKey) {
    await env.KV_AUTH.put(faqCacheKey, safeReply, { expirationTtl: FAQ_CACHE_TTL_SEC });
  }

  return jsonResponse({ reply: safeReply, cached: false }, 200);
}
