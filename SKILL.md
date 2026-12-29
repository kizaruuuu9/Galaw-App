---
name: galaw-ai-rules
description: Architecture, permissions, quota guardrails, and exact project map for the Galaw offline-first Java Android app and Cloudflare Workers/D1 backend. Read first on any task in this repo, even if the prompt does not name Galaw.
---

# Galaw — AI Access, Architecture & Workflow Rules

## Token-Efficient Context Loading

Read **this file only** at task start, then open **only** the specific source files needed for the requested change using the map below. Do **not** bulk-read `references/spec.md` or `references/PLAN.md` unless a historical design requirement is explicitly referenced; those files cover the initial bootstrap and are superseded here where later updates apply.

### Exact Code Map
- **Android (`com.example.galaw`):** `app/src/main/java/com/example/galaw/`
  - `data/local/` — `AppDatabase` (`galaw.db`, Room `version = 2`, `ALL_MIGRATIONS = {MIGRATION_1_2}`), DAOs, entities (`is_unilateral`, `LoggedSetEntity.side`), `StarterDataSeeder`, `ExerciseLibrarySeeder`
  - `data/remote/` — `ApiClient`, `GalawApiService`, `dto/`
  - `data/repo/` — `ExerciseRepository`, `WorkoutRepository`, `SessionRepository`, `RestTimerRepository` (write locally to Room, queue remote deletes, schedule debounced automatic sync)
  - `sync/` — `TokenStore`, `SyncManager` (`NetworkType.CONNECTED` periodic + 4s debounced WorkManager sync; no manual sync UI), `SyncWorker`, `SyncEngine`, `RoomLocalSyncStore`, `PendingRemoteDeletesStore`, `ClientKeyDeriver`
  - `timer/` — `RestTimerService` (timestamp-based foreground countdown + `PendingIntent` deep-link to active session; cancelled immediately on session end/discard), `RestTimerCalculator`, `BootReceiver`
  - `common/` — `ErrorSanitizer` (strips URLs, Cloudflare/D1/KV/Room/SQLite/Gemini names before displaying errors)
  - `ui/` — `MainActivity` (auth gate, drawer host, foreground auto-sync, paused-sync re-auth prompt), `auth/`, `home/`, `workouts/`, `exercises/`, `session/` (`ActiveWorkoutFragment`, `ActiveSessionAdapter`, `ActiveWorkoutViewModel`, `ProgressDeltaCalculator`, `SessionLaunchHelper`), `schedule/`, `stats/`, `library/`, `settings/`, `assistant/`, `common/` (`UnitPreferences`, `DrawerHost`, `AppErrorDialog`)
- **Backend (`galaw-worker`):** `worker/`
  - `wrangler.jsonc` — Worker `galaw-worker`, D1 binding `DB` (`galaw-db`), KV binding `KV_AUTH`
  - `migrations/` — `0001_initial.sql`, `0002_unilateral.sql`
  - `src/` — `index.ts`, `auth.ts`, `sync.ts`, `crypto.ts`, `resend.ts`, `types.ts` (plus assistant route)
  - `test/` — `worker.test.ts`

## Allowed

1. **Full-stack reasoning** — Always verify cross-layer impact together across Android Room/UI, sync DTOs, Worker routes, and D1 SQL migrations (for example, adding a column requires updating the Room entity, `MIGRATION_*`, `SyncDtos`, `RoomLocalSyncStore`, `worker/migrations/*.sql`, `worker/src/types.ts`, and `worker/src/sync.ts`).
2. **Backend deployment & credential handling (CLI / server-side only)** — Running `npx.cmd wrangler d1 migrations apply galaw-db --remote`, `npx.cmd wrangler deploy`, and `npx.cmd wrangler secret put ...` inside `worker/` is permitted when backend/schema/secret changes require it. Keep secrets strictly in `wrangler secret` and gitignored `.dev.vars`.
3. **Free-tier & quota optimization (Cloudflare + Gemini)** — Default to designs that stay comfortably inside free tiers:
   - Incremental `updated_at_ms` delta syncs triggered automatically via WorkManager (`NetworkType.CONNECTED`, debounced on writes + foreground/periodic). Never add a manual sync button.
   - Assistant endpoint caches FAQ answers in `KV_AUTH`, enforces per-user cooldown (`429`), restricts chat history length and `maxOutputTokens`, and sends compact user progress summaries rather than raw logs.
4. **Minimal dependencies** — Keep the APK lean; stay in pure **Java + XML Views + MVVM** and avoid adding heavy libraries or Gradle plugins without explicit approval.

## Not Allowed

1. **No backend or infrastructure leaks in UI/errors** — Never show `"Cloudflare"`, `"Workers"`, `"D1"`, `"KV"`, `"Room"`, `"SQLite"`, `"Gemini"`, or API/Worker hostnames/URLs in any UI string, dialog, toast, placeholder, or AI assistant response. Route all user-visible failures through `ErrorSanitizer` / `AppErrorDialog`.
2. **No secrets in client code, Git, or outputs** — Never hardcode `JWT_SECRET`, `PEPPER`, `SALT_SECRET`, `RESEND_API_KEY`, `GEMINI_API_KEY`, client secrets, passwords, `clientKey`, or user tokens in Android code, layouts, logs, or responses.
3. **No Jetpack Compose / Kotlin app rewrite** — App UI uses XML ViewBinding/DataBinding + Java Fragments + Material 3 components + MPAndroidChart.
4. **No blocking DB/network work on the main thread** — Room writes/queries run via LiveData or `AppDatabase.ioExecutor()`; logging and workouts must work 100% offline.
5. **No destructive migrations or unauthenticated/cross-user data access** — Never use `fallbackToDestructiveMigration()`. Never return or mutate rows without verifying JWT `sub` (`401` on missing/invalid auth, `403` on ownership mismatch). Never wipe local Room offline data when sync receives `401`/`403`; pause sync (`TokenStore.setSyncAuthPaused(true)`) and prompt re-authentication instead.
6. **No shell-based file edits or browser automation** — Edit files with IDE tools (`replace_file_content`, `multi_replace_file_content`, `write_file`), never `sed`/`awk`/`echo >` or browser driving.

## Non-Negotiable App & Data Invariants

- **Canonical storage & global units:** Store canonical `kg`, `metres`, `seconds`, and epoch `ms` in Room and D1. Convert display/input dynamically via `UnitPreferences` (`observeIsLbs` drives live updates across Home, Stats/Charts, Active Workout, Exercise Detail, and Hints). Settings is the single place to switch `kg`/`lbs`.
- **Unilateral & strict session-matching progress:**
  - Unilateral exercises carry `is_unilateral = 1` and generate independent `L` / `R` sets (`side = "L" | "R"`, displayed as `1L` / `1R`, bilateral `null`).
  - Inline deltas (green `+`, neutral gray `0`, red `-`/errors — never overuse red for neutral/positive states) only compare against the **last completed session of the exact same `template_id` + `exercise_id` + `set_index` + `side`**. Show no delta on a user's first session of a workout.
  - Deleted workout sessions and logged sets are **hard-deleted** in both Room and D1 (via `PendingRemoteDeletesStore` + `hardDeleteSession`/`hardDeleteLoggedSet`) so deleted history never leaks into deltas. Soft tombstones (`is_deleted = 1`) apply to folders/templates/exercises.
- **Active logging & timer behavior:** Sets auto-log on valid Weight + Reps without focus loss or cursor jumping (avoid full adapter rebinds while editing). Each set auto-starts the rest timer at most once. Multi-session launches on different templates are allowed (with an optional `"Don't show this again"` notice); same-template launches prompt **Continue Session** / **End Session**. Elapsed and rest times derive from stored timestamps (`System.currentTimeMillis()`).
- **Auth & UI navigation:** Mandatory login gate (Google OAuth + email/password) while keeping signed-in users logged in offline. Persistent offline hamburger drawer across all app screens. Dark obsidian + crimson-red palette across all screens. Minimal required permissions in `AndroidManifest.xml`.

## Verification Checklist (Windows / PowerShell)

In PowerShell 5.1, never chain commands with `&&`; run separately or check `$LASTEXITCODE`:
- **Worker tests:** `npm.cmd test` in `worker/`
- **Remote D1 migration (when `worker/migrations/` changes):** `npx.cmd wrangler d1 migrations apply galaw-db --remote` in `worker/`
- **Worker deploy (when `worker/src/` changes):** `npx.cmd wrangler deploy` in `worker/`
- **Android tests & release verification:** `:app:assembleDebug :app:testDebugUnitTest :app:assembleRelease --rerun-tasks` via Gradle build tool
