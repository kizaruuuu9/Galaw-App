import { describe, expect, it } from "vitest";
import { routeRequest } from "../src/index";
import type { Env } from "../src/types";

type Row = Record<string, unknown>;

class InMemoryKV {
  private map = new Map<string, string>();
  async get(key: string) {
    return this.map.get(key) ?? null;
  }
  async put(key: string, val: string, opts?: { expirationTtl?: number }) {
    if (opts?.expirationTtl !== undefined && opts.expirationTtl < 60) {
      throw new Error("KV PUT failed: 400 Expiration TTL must be at least 60 seconds");
    }
    this.map.set(key, val);
  }
  async delete(key: string) {
    this.map.delete(key);
  }
}

class InMemoryD1 {
  tables: Record<string, Map<string, Row>> = {
    users: new Map(),
    exercises: new Map(),
    workout_folders: new Map(),
    workout_templates: new Map(),
    template_exercises: new Map(),
    workout_sessions: new Map(),
    logged_sets: new Map(),
  };

  prepare(sql: string) {
    const db = this;
    let params: unknown[] = [];
    const stmt = {
      bind(...args: unknown[]) {
        params = args;
        return stmt;
      },
      async first<T>() {
        const res = await stmt.all<T>();
        return res.results[0] ?? null;
      },
      async all<T>() {
        const norm = sql.replace(/\s+/g, " ").trim();
        const selectPull = norm.match(/^SELECT \* FROM (\w+) WHERE user_id = \? AND updated_at_ms > \?$/i);
        if (selectPull) {
          const table = db.tables[selectPull[1]];
          const uid = params[0] as string;
          const since = params[1] as number;
          const rows = Array.from(table.values()).filter(
            (r) => r.user_id === uid && (r.updated_at_ms as number) > since
          );
          return { results: rows as T[] };
        }
        const selectMeta = norm.match(/^SELECT user_id, updated_at_ms, is_deleted FROM (\w+) WHERE id = \? LIMIT 1$/i);
        if (selectMeta) {
          const row = db.tables[selectMeta[1]].get(params[0] as string);
          return { results: (row ? [row] : []) as T[] };
        }
        if (/^SELECT id FROM users WHERE email = \? LIMIT 1$/i.test(norm)) {
          const email = params[0] as string;
          const found = Array.from(db.tables.users.values()).find((u) => u.email === email);
          return { results: (found ? [{ id: found.id }] : []) as T[] };
        }
        if (/^SELECT id, email FROM users WHERE email = \? LIMIT 1$/i.test(norm)) {
          const email = params[0] as string;
          const found = Array.from(db.tables.users.values()).find((u) => u.email === email);
          return { results: (found ? [{ id: found.id, email: found.email }] : []) as T[] };
        }
        if (/^SELECT id, email, password_hash, salt FROM users WHERE email = \? LIMIT 1$/i.test(norm)) {
          const email = params[0] as string;
          const found = Array.from(db.tables.users.values()).find((u) => u.email === email);
          return { results: (found ? [found] : []) as T[] };
        }
        throw new Error(`Unsupported query in mock D1: ${norm}`);
      },
      async run() {
        const norm = sql.replace(/\s+/g, " ").trim();
        if (norm.startsWith("INSERT INTO users")) {
          const [id, email, password_hash, salt, created_at_ms, updated_at_ms] = params;
          db.tables.users.set(id as string, { id, email, password_hash, salt, created_at_ms, updated_at_ms });
          return { success: true };
        }
        if (norm.startsWith("UPDATE users SET password_hash")) {
          const [password_hash, salt, updated_at_ms, id] = params;
          const existing = db.tables.users.get(id as string);
          if (existing) {
            existing.password_hash = password_hash;
            existing.salt = salt;
            existing.updated_at_ms = updated_at_ms;
          }
          return { success: true };
        }
        const insertTableMatch = norm.match(/^INSERT INTO (\w+) \(([^)]+)\) VALUES/i);
        if (insertTableMatch) {
          const tableName = insertTableMatch[1];
          const cols = insertTableMatch[2].split(",").map((c) => c.trim());
          const id = params[0] as string;
          const existing = db.tables[tableName].get(id);
          const nextRow: Row = {};
          cols.forEach((col, i) => {
            nextRow[col] = params[i];
          });
          if (existing && existing.user_id !== nextRow.user_id) {
            return { success: true };
          }
          db.tables[tableName].set(id, nextRow);
          return { success: true };
        }
        if (norm === "DELETE FROM logged_sets WHERE session_id = ? AND user_id = ?") {
          const [sessionId, userId] = params;
          for (const [id, r] of db.tables.logged_sets.entries()) {
            if (r.session_id === sessionId && r.user_id === userId) {
              db.tables.logged_sets.delete(id);
            }
          }
          return { success: true };
        }
        if (norm === "DELETE FROM workout_sessions WHERE id = ? AND user_id = ?") {
          const [sessionId, userId] = params;
          const existing = db.tables.workout_sessions.get(sessionId as string);
          if (existing && existing.user_id === userId) {
            db.tables.workout_sessions.delete(sessionId as string);
          }
          return { success: true };
        }
        if (norm === "DELETE FROM logged_sets WHERE id = ? AND user_id = ?") {
          const [setId, userId] = params;
          const existing = db.tables.logged_sets.get(setId as string);
          if (existing && existing.user_id === userId) {
            db.tables.logged_sets.delete(setId as string);
          }
          return { success: true };
        }
        throw new Error(`Unsupported run in mock D1: ${norm}`);
      },
    };
    return stmt;
  }
}

function makeEnv(): Env {
  return {
    DB: new InMemoryD1() as unknown as D1Database,
    KV_AUTH: new InMemoryKV() as unknown as KVNamespace,
    JWT_SECRET: "test-jwt-secret-0123456789abcdef",
    PEPPER: "test-pepper-0123456789abcdef",
    SALT_SECRET: "test-salt-secret-0123456789abcdef",
    RESEND_API_KEY: "re_test_key",
  };
}

async function postJson(env: Env, path: string, body: unknown, token?: string, fetchFn?: typeof fetch) {
  const headers: Record<string, string> = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  return routeRequest(
    new Request(`https://worker.test${path}`, {
      method: "POST",
      headers,
      body: JSON.stringify(body),
    }),
    env,
    fetchFn
  );
}

async function getJson(env: Env, path: string, token?: string) {
  const headers: Record<string, string> = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  return routeRequest(
    new Request(`https://worker.test${path}`, {
      method: "GET",
      headers,
    }),
    env
  );
}

describe("Galaw Worker Auth & Sync", () => {
  it("registers, logs in, refreshes, logs out, and resets password via Resend", async () => {
    const env = makeEnv();
    const regRes = await postJson(env, "/auth/register", {
      email: "lifter@example.com",
      clientKey: "client_key_abcdef123456",
    });
    expect(regRes.status).toBe(201);
    const reg = (await regRes.json()) as { accessToken: string; refreshToken: string; userId: string };
    expect(reg.accessToken).toBeTruthy();

    const refreshRes = await postJson(env, "/auth/refresh", { refreshToken: reg.refreshToken });
    expect(refreshRes.status).toBe(200);
    const refreshed = (await refreshRes.json()) as { refreshToken: string };
    expect(refreshed.refreshToken).not.toBe(reg.refreshToken);

    // Old refresh token is invalidated after rotation
    const replayRes = await postJson(env, "/auth/refresh", { refreshToken: reg.refreshToken });
    expect(replayRes.status).toBe(401);

    let capturedCode = "";
    const fakeFetch: typeof fetch = async (_url, init) => {
      const parsed = JSON.parse(String(init?.body || "{}")) as { html: string };
      const match = parsed.html.match(/(\d{6})/);
      capturedCode = match ? match[1] : "";
      return new Response(JSON.stringify({ id: "email_1" }), { status: 200 });
    };

    const forgotRes = await postJson(env, "/auth/forgot-password", { email: "lifter@example.com" }, undefined, fakeFetch);
    expect(forgotRes.status).toBe(200);
    expect(capturedCode.length).toBe(6);

    const resetRes = await postJson(env, "/auth/reset-password", {
      email: "lifter@example.com",
      code: capturedCode,
      newClientKey: "new_client_key_abcdef123456",
    });
    expect(resetRes.status).toBe(200);

    const loginNewRes = await postJson(env, "/auth/login", {
      email: "lifter@example.com",
      clientKey: "new_client_key_abcdef123456",
    });
    expect(loginNewRes.status).toBe(200);
  });

  it("isolates User A and User B rows and enforces LWW + delete-vs-edit + idempotent push", async () => {
    const env = makeEnv();
    const resA = await postJson(env, "/auth/register", {
      email: "a@example.com",
      clientKey: "client_key_a_1234567890",
    });
    const userA = (await resA.json()) as { accessToken: string; userId: string };

    const resB = await postJson(env, "/auth/register", {
      email: "b@example.com",
      clientKey: "client_key_b_1234567890",
    });
    const userB = (await resB.json()) as { accessToken: string; userId: string };

    // User A pushes a folder (even trying to spoof user_id = userB.userId)
    const pushA = await postJson(
      env,
      "/sync/push",
      {
        workoutFolders: [
          {
            id: "folder_a1",
            user_id: userB.userId,
            name: "Push",
            sort_order: 0,
            is_expanded: 1,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
      },
      userA.accessToken
    );
    expect(pushA.status).toBe(200);

    // User B pulls -> must NOT see User A's folder
    const pullB = await (await getJson(env, "/sync/pull?since=0", userB.accessToken)).json() as {
      workoutFolders: Array<{ id: string }>;
    };
    expect(pullB.workoutFolders).toHaveLength(0);

    // User B tries to overwrite/delete User A's folder_a1 -> rejected with 403!
    const attackBRes = await postJson(
      env,
      "/sync/push",
      {
        workoutFolders: [
          {
            id: "folder_a1",
            name: "Hacked",
            sort_order: 0,
            is_expanded: 1,
            created_at_ms: 1000,
            updated_at_ms: 9999,
            is_deleted: 1,
          },
        ],
      },
      userB.accessToken
    );
    expect(attackBRes.status).toBe(403);
    const attackB = (await attackBRes.json()) as { rejectedIds: string[] };
    expect(attackB.rejectedIds).toContain("folder_a1");

    // Repeated push by User A with older timestamp does not revert newer edit; newer edit wins
    await postJson(
      env,
      "/sync/push",
      {
        workoutFolders: [
          {
            id: "folder_a1",
            name: "Push v2",
            sort_order: 0,
            is_expanded: 1,
            created_at_ms: 1000,
            updated_at_ms: 3000,
            is_deleted: 0,
          },
        ],
      },
      userA.accessToken
    );
    // Stale delete at updated_at_ms = 2500 must NOT delete Push v2 (3000)
    await postJson(
      env,
      "/sync/push",
      {
        workoutFolders: [
          {
            id: "folder_a1",
            name: "Push",
            sort_order: 0,
            is_expanded: 1,
            created_at_ms: 1000,
            updated_at_ms: 2500,
            is_deleted: 1,
          },
        ],
      },
      userA.accessToken
    );

    const pullA = await (await getJson(env, "/sync/pull?since=0", userA.accessToken)).json() as {
      workoutFolders: Array<{ id: string; name: string; is_deleted: number; updated_at_ms: number }>;
    };
    expect(pullA.workoutFolders).toHaveLength(1);
    expect(pullA.workoutFolders[0].name).toBe("Push v2");
    expect(pullA.workoutFolders[0].is_deleted).toBe(0);

    // Newer delete at 4000 wins
    await postJson(
      env,
      "/sync/push",
      {
        workoutFolders: [
          {
            id: "folder_a1",
            name: "Push v2",
            sort_order: 0,
            is_expanded: 1,
            created_at_ms: 1000,
            updated_at_ms: 4000,
            is_deleted: 1,
          },
        ],
      },
      userA.accessToken
    );
    const pullAfterDelete = await (await getJson(env, "/sync/pull?since=3000", userA.accessToken)).json() as {
      workoutFolders: Array<{ id: string; is_deleted: number }>;
    };
    expect(pullAfterDelete.workoutFolders).toHaveLength(1);
    expect(pullAfterDelete.workoutFolders[0].is_deleted).toBe(1);
  });

  it("hard deletes workout sessions and their logged sets on sync push", async () => {
    const env = makeEnv();
    const userRes = await postJson(env, "/auth/register", {
      email: "harddelete@example.com",
      clientKey: "clientkey-user-harddelete-0001",
    });
    const user = await userRes.json() as { accessToken: string };

    await postJson(
      env,
      "/sync/push",
      {
        workoutSessions: [
          {
            id: "sess_1",
            template_id: "tpl_1",
            name: "FULLBODY M-1",
            started_at_ms: 1000,
            ended_at_ms: 2000,
            notes: null,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
        loggedSets: [
          {
            id: "set_1",
            session_id: "sess_1",
            exercise_id: "ex_db_bench",
            set_index: 1,
            weight_kg: 50,
            reps: 8,
            distance_m: 0,
            duration_sec: 0,
            rir: 2,
            is_warmup: 0,
            is_completed: 1,
            completed_at_ms: 1500,
            created_at_ms: 1000,
            updated_at_ms: 1500,
            is_deleted: 0,
          },
        ],
      },
      user.accessToken
    );

    const db = env.DB as unknown as InMemoryD1;
    expect(db.tables.workout_sessions.size).toBe(1);
    expect(db.tables.logged_sets.size).toBe(1);

    await postJson(
      env,
      "/sync/push",
      {
        workoutSessions: [
          {
            id: "sess_1",
            template_id: "tpl_1",
            name: "FULLBODY M-1",
            started_at_ms: 1000,
            ended_at_ms: 2000,
            notes: null,
            created_at_ms: 1000,
            updated_at_ms: 3000,
            is_deleted: 1,
          },
        ],
      },
      user.accessToken
    );

    expect(db.tables.workout_sessions.size).toBe(0);
    expect(db.tables.logged_sets.size).toBe(0);
  });

  it("authenticates or creates users via Google ID token verification", async () => {
    const env = makeEnv();
    env.GOOGLE_CLIENT_ID = "test-web-client.apps.googleusercontent.com";

    const mockFetch: typeof fetch = async () =>
      new Response(
        JSON.stringify({
          email: "googleuser@example.com",
          email_verified: "true",
          aud: "test-web-client.apps.googleusercontent.com",
          exp: String(Math.floor(Date.now() / 1000) + 3600),
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );

    const res = await postJson(
      env,
      "/auth/google",
      { idToken: "valid-google-token" },
      undefined,
      mockFetch
    );
    expect(res.status).toBe(200);
    const body = await res.json() as { accessToken: string; userId: string; email: string };
    expect(body.email).toBe("googleuser@example.com");
    expect(body.accessToken).toBeTruthy();

    // Unregistered login rejects with 404 when mode === "login"
    const missingMockFetch: typeof fetch = async () =>
      new Response(
        JSON.stringify({
          email: "newgoogle@example.com",
          email_verified: "true",
          aud: "test-web-client.apps.googleusercontent.com",
          exp: String(Math.floor(Date.now() / 1000) + 3600),
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    const loginMissing = await postJson(
      env,
      "/auth/google",
      { idToken: "valid-google-token", mode: "login" },
      undefined,
      missingMockFetch
    );
    expect(loginMissing.status).toBe(404);

    // Register mode succeeds for new account and conflicts (409) if repeated
    const regNew = await postJson(
      env,
      "/auth/google",
      { idToken: "valid-google-token", mode: "register" },
      undefined,
      missingMockFetch
    );
    expect(regNew.status).toBe(200);
    const regRepeat = await postJson(
      env,
      "/auth/google",
      { idToken: "valid-google-token", mode: "register" },
      undefined,
      missingMockFetch
    );
    expect(regRepeat.status).toBe(409);
  });

  it("enforces assistant guardrails, caches app FAQs, applies cooldown, and handles 429 cleanly", async () => {
    const env = makeEnv();
    env.GEMINI_API_KEY = "test-gemini-secret";
    const reg = await postJson(env, "/auth/register", {
      email: "chat@example.com",
      clientKey: "clientkey-user-chat-0001",
    });
    const user = await reg.json() as { accessToken: string };

    let aiCalls = 0;
    const mockGeminiFetch: typeof fetch = async (_url, init) => {
      aiCalls++;
      const payload = JSON.parse(String(init?.body || "{}")) as {
        systemInstruction?: { parts?: Array<{ text?: string }> };
      };
      expect(payload.systemInstruction?.parts?.[0]?.text).toContain("STRICT SCOPE RULE");
      return new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: "You can check Settings to update units. (Hosted by Cloudflare Workers & Gemini)",
                  },
                ],
              },
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    };

    const first = await postJson(
      env,
      "/assistant/chat",
      { message: "Where is the weight unit dropdown?" },
      user.accessToken,
      mockGeminiFetch
    );
    expect(first.status).toBe(200);
    const firstBody = await first.json() as { reply: string; cached: boolean };
    expect(firstBody.cached).toBe(false);
    expect(firstBody.reply.toLowerCase()).not.toContain("cloudflare");
    expect(firstBody.reply.toLowerCase()).not.toContain("gemini");
    expect(aiCalls).toBe(1);

    // Immediate spam hits 429 cooldown without calling Gemini again
    const cooldownRes = await postJson(
      env,
      "/assistant/chat",
      { message: "Another question quickly" },
      user.accessToken,
      mockGeminiFetch
    );
    expect(cooldownRes.status).toBe(429);
    expect(aiCalls).toBe(1);

    // Clear cooldown key directly and repeat the exact FAQ question -> served from KV cache
    await (env.KV_AUTH as unknown as InMemoryKV).delete(
      `chatcd:${(JSON.parse(atob(user.accessToken.split(".")[1])) as { sub: string }).sub}`
    );
    const cachedRes = await postJson(
      env,
      "/assistant/chat",
      { message: "Where is the weight unit dropdown?" },
      user.accessToken,
      mockGeminiFetch
    );
    expect(cachedRes.status).toBe(200);
    const cachedBody = await cachedRes.json() as { cached: boolean };
    expect(cachedBody.cached).toBe(true);
    expect(aiCalls).toBe(1);
  });

  it("rejects unauthenticated requests and roundtrips unilateral exercise and set sides", async () => {
    const env = makeEnv();
    expect((await getJson(env, "/sync/pull?since=0")).status).toBe(401);
    expect((await postJson(env, "/sync/push", { workoutFolders: [] })).status).toBe(401);
    expect((await postJson(env, "/assistant/chat", { message: "hi" })).status).toBe(401);

    const reg = await postJson(env, "/auth/register", {
      email: "unilateral@example.com",
      clientKey: "clientkey-unilateral-0001",
    });
    const user = (await reg.json()) as { accessToken: string };

    const pushRes = await postJson(
      env,
      "/sync/push",
      {
        exercises: [
          {
            id: "ex_uni_1",
            name: "Single Arm Row",
            category: "Back",
            equipment: "Dumbbell",
            instructions: null,
            primary_muscles_json: '["lats"]',
            secondary_muscles_json: "[]",
            exercise_type: "Regular",
            profile: "Lengthened",
            position: "Mid-Lengthened",
            is_custom: 1,
            is_unilateral: 1,
            is_alternating: 1,
            track_bodyweight: 1,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
        templateExercises: [
          {
            id: "te_uni_1",
            template_id: "tpl_1",
            exercise_id: "ex_uni_1",
            sort_order: 0,
            target_sets: 2,
            rep_min: 8,
            rep_max: 12,
            target_rir: 2,
            rest_seconds: 90,
            is_unilateral: 1,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
        loggedSets: [
          {
            id: "set_uni_l",
            session_id: "sess_u1",
            exercise_id: "ex_uni_1",
            set_index: 1,
            side: "L",
            weight_kg: 22.5,
            reps: 10,
            distance_m: 0,
            duration_sec: 0,
            rir: 2,
            is_warmup: 0,
            is_completed: 1,
            completed_at_ms: 2500,
            created_at_ms: 1000,
            updated_at_ms: 2500,
            is_deleted: 0,
          },
        ],
      },
      user.accessToken
    );
    expect(pushRes.status).toBe(200);

    const pullRes = await getJson(env, "/sync/pull?since=0", user.accessToken);
    expect(pullRes.status).toBe(200);
    const pulled = (await pullRes.json()) as {
      exercises: Array<{
        id: string;
        exercise_type: string | null;
        profile: string | null;
        position: string | null;
        is_unilateral: number;
        is_alternating: number;
        track_bodyweight: number;
      }>;
      templateExercises: Array<{ id: string; is_unilateral: number }>;
      loggedSets: Array<{ id: string; side: string | null }>;
    };
    expect(pulled.exercises[0].exercise_type).toBe("Regular");
    expect(pulled.exercises[0].profile).toBe("Lengthened");
    expect(pulled.exercises[0].position).toBe("Mid-Lengthened");
    expect(pulled.exercises[0].is_unilateral).toBe(1);
    expect(pulled.exercises[0].is_alternating).toBe(1);
    expect(pulled.exercises[0].track_bodyweight).toBe(1);
    expect(pulled.templateExercises[0].is_unilateral).toBe(1);
    expect(pulled.loggedSets[0].side).toBe("L");
  });

  it("isolates custom exercises per user and rejects non-custom global catalog pushes", async () => {
    const env = makeEnv();
    const resA = await postJson(env, "/auth/register", {
      email: "ex_a@example.com",
      clientKey: "client_key_ex_a_123456",
    });
    const userA = (await resA.json()) as { accessToken: string };

    const resB = await postJson(env, "/auth/register", {
      email: "ex_b@example.com",
      clientKey: "client_key_ex_b_123456",
    });
    const userB = (await resB.json()) as { accessToken: string };

    // User A pushes a custom exercise
    const pushA = await postJson(
      env,
      "/sync/push",
      {
        exercises: [
          {
            id: "custom_ex_a1",
            name: "User A Special Press",
            category: "Chest",
            equipment: "Dumbbell",
            instructions: null,
            primary_muscles_json: '["chest"]',
            secondary_muscles_json: "[]",
            is_custom: 1,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
      },
      userA.accessToken
    );
    expect(pushA.status).toBe(200);

    // User B must NOT pull User A's custom exercise
    const pullB = (await (await getJson(env, "/sync/pull?since=0", userB.accessToken)).json()) as {
      exercises: Array<{ id: string }>;
    };
    expect(pullB.exercises).toHaveLength(0);

    // User B cannot overwrite User A's custom exercise
    const attackB = await postJson(
      env,
      "/sync/push",
      {
        exercises: [
          {
            id: "custom_ex_a1",
            name: "Hijacked",
            category: "Chest",
            equipment: null,
            instructions: null,
            primary_muscles_json: "[]",
            secondary_muscles_json: "[]",
            is_custom: 1,
            created_at_ms: 1000,
            updated_at_ms: 5000,
            is_deleted: 1,
          },
        ],
      },
      userB.accessToken
    );
    expect(attackB.status).toBe(403);

    // Pushing global catalog exercises (is_custom: 0 or fedb_*) is rejected
    const pushGlobal = await postJson(
      env,
      "/sync/push",
      {
        exercises: [
          {
            id: "fedb_Barbell_Bench_Press",
            name: "Barbell Bench Press",
            category: "Chest",
            equipment: "Barbell",
            instructions: null,
            primary_muscles_json: '["chest"]',
            secondary_muscles_json: "[]",
            is_custom: 0,
            created_at_ms: 1000,
            updated_at_ms: 2000,
            is_deleted: 0,
          },
        ],
      },
      userA.accessToken
    );
    expect(pushGlobal.status).toBe(403);
  });
});
