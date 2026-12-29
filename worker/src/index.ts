import {
  handleForgotPassword,
  handleGoogleAuth,
  handleLogin,
  handleLogout,
  handleRefresh,
  handleRegister,
  handleResetPassword,
  jsonResponse,
} from "./auth";
import { verifyJwt } from "./crypto";
import { handleAssistantChat } from "./assistant";
import { handleSyncPull, handleSyncPush } from "./sync";
import type { Env } from "./types";

export async function routeRequest(
  request: Request,
  env: Env,
  fetchFn?: typeof fetch
): Promise<Response> {
  try {
    return await dispatchRequest(request, env, fetchFn);
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Internal server error";
    return jsonResponse({ error: msg }, 500);
  }
}

async function dispatchRequest(
  request: Request,
  env: Env,
  fetchFn?: typeof fetch
): Promise<Response> {
  const effectiveFetch = fetchFn ?? ((input: RequestInfo | URL, init?: RequestInit) => fetch(input, init));
  if (request.method === "OPTIONS") {
    return jsonResponse({ ok: true }, 204);
  }

  const url = new URL(request.url);
  const path = url.pathname;

  if (request.method === "GET" && path === "/health") {
    return jsonResponse({ ok: true });
  }
  if (request.method === "POST" && path === "/auth/register") {
    return handleRegister(request, env);
  }
  if (request.method === "POST" && path === "/auth/login") {
    return handleLogin(request, env);
  }
  if (request.method === "POST" && path === "/auth/google") {
    return handleGoogleAuth(request, env, effectiveFetch);
  }
  if (request.method === "POST" && path === "/auth/refresh") {
    return handleRefresh(request, env);
  }
  if (request.method === "POST" && path === "/auth/logout") {
    return handleLogout(request, env);
  }
  if (request.method === "POST" && path === "/auth/forgot-password") {
    return handleForgotPassword(request, env, effectiveFetch);
  }
  if (request.method === "POST" && path === "/auth/reset-password") {
    return handleResetPassword(request, env);
  }

  if (path === "/sync/push" || path === "/sync/pull" || path === "/assistant/chat") {
    const authHeader = request.headers.get("Authorization") || "";
    const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    const jwt = token ? await verifyJwt(token, env.JWT_SECRET) : null;
    if (!jwt) {
      return jsonResponse({ error: "Unauthorized" }, 401);
    }
    if (request.method === "POST" && path === "/sync/push") {
      return handleSyncPush(request, env, jwt.sub);
    }
    if (request.method === "GET" && path === "/sync/pull") {
      return handleSyncPull(request, env, jwt.sub);
    }
    if (request.method === "POST" && path === "/assistant/chat") {
      return handleAssistantChat(request, env, jwt.sub, fetchFn);
    }
  }

  return jsonResponse({ error: "Not found" }, 404);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    return routeRequest(request, env);
  },
};
