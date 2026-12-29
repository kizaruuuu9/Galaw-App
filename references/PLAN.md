# Galaw — Engineering Implementation Plan

## 0. Architectural Decisions & Overrides
> Per `SKILL.md`, this Section 0 overrides `spec.md` where they differ.

1. **Repository Root Layout:** The Android app lives directly at the repository root (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`) rather than inside an `android/` subfolder. The Cloudflare Worker will live in `worker/` at the repository root (`D:/ARinion-Credibility/PROJECTS/Galaw/worker/`).
2. **Package & Namespace:** `com.example.galaw` (matching existing `app/build.gradle.kts`). All Java code goes under `app/src/main/java/com/example/galaw/{data/local, data/remote/dto, data/repo, sync, timer, ui}`.
3. **Pure Java + XML Views:** Existing Kotlin template file (`MainActivity.kt`) will be replaced with `MainActivity.java`. No Compose dependencies will be added.
4. **Cloudflare Free-Tier CPU Budget (10 ms CPU/request):** On Cloudflare Workers Free tier, pure-JS Argon2 exceeds the 10 ms CPU limit. The Worker **must** use native Web Crypto (`crypto.subtle.deriveBits` with `PBKDF2` + `SHA-256` and server `PEPPER` + per-user `SALT_SECRET` HMAC) or native `crypto.subtle` primitives so auth stays within the 10 ms CPU cap.
5. **Charts Library Version:** Lock `com.github.PhilJay:MPAndroidChart:v3.1.0` (pure Java Android Views) via JitPack rather than v4.0.1 Kotlin rewrite, keeping APK size small and avoiding Compose/Kotlin runtime coupling.
6. **Color Palette Override:** Reference screenshots use mint green (`#6EE7B7` / `#4ADE80`). Galaw replaces all primary/highlight greens with Crimson Red (`#DC2626` primary, `#EF4444` highlight, `#F87171` soft red text/icons, `#991B1B` secondary muscle tint, `#2A1417` red badge surface) on an obsidian dark base (`#0B0B0F` background, `#15161D` cards, `#262834` borders).
7. **Target / Compile SDK:** Preserve project template `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`.

---

## 1. Local & Remote Data Schema (Room + D1)

All tables carry sync & soft-delete columns on user-owned records:
- `id TEXT PRIMARY KEY` (UUID v4 string generated client-side)
- `user_id TEXT NOT NULL` (local guest ID `"local_guest"` before sign-in; reassigned/scoped on login; Worker always overwrites/verifies from JWT `sub`)
- `created_at_ms INTEGER NOT NULL`
- `updated_at_ms INTEGER NOT NULL`
- `is_deleted INTEGER NOT NULL DEFAULT 0`
- `dirty INTEGER NOT NULL DEFAULT 1` *(Room-only column; not stored in D1)*

### Core Tables
1. **`exercises`**
   - `id`, `user_id` (`"system"` for seeded library, or user UUID for custom)
   - `name`, `category` (Chest, Back, Legs, Shoulders, Arms, Core, Cardio, Full Body), `equipment`, `instructions`
   - `primary_muscles_json` (JSON array of canonical muscle IDs, e.g. `["chest_pectoralis"]`)
   - `secondary_muscles_json` (JSON array)
   - `is_custom INTEGER NOT NULL DEFAULT 0`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty` *(Room)*

2. **`workout_folders`**
   - `id`, `user_id`, `name`, `sort_order INTEGER NOT NULL DEFAULT 0`, `is_expanded INTEGER NOT NULL DEFAULT 1`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty`

3. **`workout_templates`**
   - `id`, `user_id`, `folder_id` (nullable FK -> `workout_folders.id`)
   - `name`, `split_tag` (e.g., `"Full Body"`), `is_edited INTEGER NOT NULL DEFAULT 0`, `scheduled_days_mask INTEGER NOT NULL DEFAULT 0`, `sort_order INTEGER NOT NULL DEFAULT 0`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty`

4. **`template_exercises`**
   - `id`, `user_id`, `template_id` (FK -> `workout_templates.id`), `exercise_id` (FK -> `exercises.id`)
   - `superset_group INTEGER NOT NULL` (1, 2, 3...), `superset_index INTEGER NOT NULL DEFAULT 0` (0=`A`, 1=`B`, 2=`C`)
   - `sort_order INTEGER NOT NULL`
   - `target_sets INTEGER NOT NULL DEFAULT 3`
   - `rep_min INTEGER NOT NULL DEFAULT 8`, `rep_max INTEGER NOT NULL DEFAULT 12`
   - `target_rir INTEGER` (nullable -> shows `"Default"` badge when null)
   - `rest_seconds INTEGER NOT NULL DEFAULT 120`
   - `tempo TEXT` (nullable -> e.g. `"3-0-1-0"`, shows `"Default"` badge when null)
   - `alternative_exercise_ids_json TEXT`
   - `notes TEXT`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty`

5. **`workout_sessions`**
   - `id`, `user_id`, `template_id` (nullable), `name`
   - `started_at_ms INTEGER NOT NULL`, `ended_at_ms INTEGER` (nullable while active), `notes TEXT`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty`

6. **`logged_sets`**
   - `id`, `user_id`, `session_id` (FK -> `workout_sessions.id`), `exercise_id` (FK -> `exercises.id`)
   - `set_index INTEGER NOT NULL`, `weight_kg REAL NOT NULL DEFAULT 0`, `reps INTEGER NOT NULL DEFAULT 0`, `distance_m REAL NOT NULL DEFAULT 0`, `duration_sec INTEGER NOT NULL DEFAULT 0`, `rir INTEGER`, `is_warmup INTEGER NOT NULL DEFAULT 0`, `is_completed INTEGER NOT NULL DEFAULT 0`, `completed_at_ms INTEGER`
   - `created_at_ms`, `updated_at_ms`, `is_deleted`, `dirty`

7. **`rest_timer_state`** *(Room-only local state, persisted across reboot)*
   - `id INTEGER PRIMARY KEY` (singleton row `1`)
   - `session_id TEXT`, `exercise_name TEXT`, `duration_sec INTEGER`, `started_at_ms INTEGER`, `paused_at_ms INTEGER`, `accumulated_pause_ms INTEGER`, `is_running INTEGER`, `is_completed INTEGER`

8. **`sync_metadata`** *(Room-only)*
   - `user_id TEXT PRIMARY KEY`, `last_pull_cursor_ms INTEGER NOT NULL DEFAULT 0`, `last_sync_at_ms INTEGER NOT NULL DEFAULT 0`

---

## 2. Backend API Contract (Cloudflare Worker — Phase 4)

- `POST /auth/register` — `{ email, clientKey }` -> creates user, returns `{ accessToken, refreshToken, userId }`
- `POST /auth/login` — `{ email, clientKey }` -> verifies salted+peppered hash, returns `{ accessToken, refreshToken, userId }`
- `POST /auth/refresh` — `{ refreshToken }` -> rotates refresh token in KV, issues new JWT
- `POST /auth/logout` — revokes refresh token in KV
- `POST /auth/forgot-password` — `{ email }` -> stores 6-digit code/token in KV (TTL 15 min) + sends via Resend
- `POST /auth/reset-password` — `{ email, code, newClientKey }` -> verifies KV code, updates user hash, revokes sessions
- `POST /sync/push` *(JWT)* — accepts batched dirty rows per table; enforces `user_id = jwt.sub`; LWW conflict check (`incoming.updated_at_ms >= existing.updated_at_ms`, with soft-delete tombstones preserved); idempotent on repeated pushes.
- `GET /sync/pull?since=<epoch_ms>` *(JWT)* — returns all rows for `jwt.sub` with `updated_at_ms > since` (including `is_deleted = 1` tombstones) + server `cursorMs`.

---

## 3. UI Palette & Screen Map

### Crimson-Red Dark Palette Tokens (`colors.xml`)
- `bg_obsidian`: `#0B0B0F`
- `surface_card`: `#15161D`
- `surface_elevated`: `#1C1E28`
- `surface_chip`: `#1E202B`
- `border_subtle`: `#262834`
- `red_primary`: `#DC2626`
- `red_primary_pressed`: `#B91C1C`
- `red_highlight`: `#EF4444`
- `red_soft_text`: `#F87171`
- `red_badge_bg`: `#2A1417`
- `red_secondary_muscle`: `#991B1B`
- `amber_badge_text`: `#F59E0B`
- `amber_badge_bg`: `#291D0E`
- `text_primary`: `#F5F6FA`
- `text_secondary`: `#A1A6B8`
- `text_muted`: `#6B7280`
- `text_on_red`: `#FFFFFF`

### Screens
- `MainActivity` (Bottom Nav Host: Home, Stats, Workouts, Library/Profile)
- `WorkoutsFragment` (Folders + Workout Cards + Search/Create/Filter toolbar)
- `WorkoutDetailFragment` (Breakdown card + Reorderable `1A`/`2A` exercise list + Action popup + Sticky `Start`/`Schedule` bar)
- `WorkoutBreakdownBottomSheet` (Full muscle group set/rep breakdown)
- `ExerciseMetadataFragment` (Prescription card + Notes & Alternatives card)
- `ExerciseDetailFragment` (`Overview` with Anterior/Posterior red muscle diagram + `Set History` tab)
- `ActiveWorkoutFragment` (Set logger, weight/reps/RIR inputs, rest timer banner, finish/cancel session)
- `StatsFragment` (MPAndroidChart e1RM, Volume, Muscle Distribution)
- `ExercisePickerFragment` (Searchable exercise list + custom exercise creator)
- `AuthFragment` / `ProfileFragment` (Sign-in/Sign-up, Sync status, Unit toggle kg/lbs, Password Reset)

---

## 4. Phased Delivery Order (Strict Gate After Each Phase)

### Phase 0 — Project Foundation, Java/XML/MVVM Base & Crimson Theme
- **Goal:** Convert Kotlin starter template to pure Java + XML Views + MVVM structure, configure Room/Lifecycle/Navigation/Material/WorkManager dependencies in `libs.versions.toml` & `app/build.gradle.kts`, apply the crimson-red dark theme, create package layout (`data/local`, `data/remote/dto`, `data/repo`, `sync`, `timer`, `ui`), and wire `MainActivity` with the 4-tab dark bottom navigation shell.
- **Done when:** `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` pass cleanly, and app launches showing the crimson-red dark bottom-nav shell.

### Phase 1 — Offline-First Room Database, DAOs, Repositories & Migration Tests
- **Goal:** Implement all Room entities, TypeConverters, DAOs (with `user_id` filtering on every user query and single-transaction soft-delete cascades), `AppDatabase` (with exported schemas & non-destructive migration scaffold), and `ExecutorService`-backed Repositories (no main-thread DB calls). Include starter seed data for 1 sample folder + workout so Phase 2 renders immediately.
- **Done when:** Room DAO tests (insert/query/user isolation/cascade soft-delete) and Room schema/migration tests pass via `./gradlew testDebugUnitTest` (or connected test).

### Phase 2 — Workouts, Workout Detail, Exercise Metadata & Muscle Anatomy UI
- **Goal:** Build the screenshot-matched UI screens in XML + ViewBinding + MVVM:
  1. `WorkoutsFragment` (brand header, toolbar, collapsible folders, workout cards with red `Start Workout >` button)
  2. `WorkoutDetailFragment` (`WORKOUT BREAKDOWN` card, `1A`/`2A` superset drag-reorder list, 6-item 3-dot popup menu, sticky `Start`/`Schedule` bar)
  3. `ExerciseMetadataFragment` (Prescription & More grouped cards with edit dialogs)
  4. `ExerciseDetailFragment` (`Overview` + `Set History` tabs, custom vector Anterior/Posterior muscle diagram in red, Related Exercises)
  5. `ExercisePickerFragment` & `WorkoutBreakdownBottomSheet`
- **Done when:** `./gradlew assembleDebug` passes and every screen/action (create/rename/duplicate/group/reorder/remove exercise, edit metadata, view muscle highlight) works offline with Room persistence.

### Phase 3 — Active Workout Logger, Persisted Rest Timer & Progress Charts
- **Goal:** Implement `ActiveWorkoutFragment` (logging `kg`/`reps`/`RIR` sets immediately to Room), `RestTimerService` (`ForegroundService` + timestamp-based calculation + `BootReceiver` for `BOOT_COMPLETED`), and `StatsFragment` using `MPAndroidChart` (`v3.1.0`) styled in the crimson-red dark theme.
- **Done when:** Timer unit/instrumentation tests pass (pause, resume, resume after completion, simulated reboot restoration) and `./gradlew assembleDebug testDebugUnitTest` passes.

### Phase 4 — Cloudflare Worker (D1 + KV + Auth + Sync) & Password Reset
- **Goal:**
  - **4A (Backend):** Scaffold `worker/` with Wrangler config, D1 schema migrations, KV bindings, auth endpoints (Web Crypto PBKDF2 + `PEPPER` + `SALT_SECRET` + HS256 JWT), sync push/pull endpoints, and Worker automated tests (including cross-user isolation & delete-vs-edit).
  - **4B (Android Sync & Auth):** Add Retrofit/OkHttp/Gson DTOs, `TokenStore` (`EncryptedSharedPreferences`), `SyncWorker` (`WorkManager`), login/signup UI, and Android sync unit tests (offline edits on two devices, delete vs edit, repeated push, user A cannot touch user B).
  - **4C (Password Reset):** Wire Resend email code flow (`RESEND_API_KEY` in `.dev.vars` / `wrangler secret`).
- **Done when:** Worker test suite passes, Android sync tests pass, and end-to-end local/remote push-pull sync succeeds without logging secrets/tokens.

### Phase 5 — `free-exercise-db` Seeding, Release Optimization & Smoke Test
- **Goal:** Bundle `free-exercise-db` public-domain JSON text (`assets/exercises.json`), implement idempotent background seeding into Room on first launch, add complete R8 keep rules (`app/src/main/keepRules/rules.keep`) for Retrofit/Gson/Room/MPAndroidChart, and verify `./gradlew assembleRelease` + release APK smoke test.
- **Done when:** `./gradlew assembleRelease` succeeds with R8 minification/optimization enabled, seeded 800+ exercises search/filter cleanly, and release smoke test passes.

---

## 5. Current Library Versions (Verified)
- `androidx.core:core`: `1.20.0`
- `androidx.appcompat:appcompat`: `1.8.0`
- `com.google.android.material:material`: `1.14.0`
- `androidx.constraintlayout:constraintlayout`: `2.2.2`
- `androidx.recyclerview:recyclerview`: `1.4.0`
- `androidx.navigation:navigation-fragment`: `2.10.2`
- `androidx.lifecycle:lifecycle-viewmodel`: `2.11.1`
- `androidx.lifecycle:lifecycle-livedata`: `2.11.1`
- `androidx.room:room-runtime` / `room-compiler` / `room-testing`: `2.8.5`
- `androidx.work:work-runtime`: `2.12.0`
- `androidx.security:security-crypto`: `1.1.0`
- `com.squareup.retrofit2:retrofit` / `converter-gson`: `3.0.0`
- `com.squareup.okhttp3:okhttp`: `5.5.1`
- `com.google.code.gson:gson`: `2.15.0`
- `com.github.PhilJay:MPAndroidChart`: `v3.1.0`
- `junit:junit`: `4.13.2`
- `androidx.test.ext:junit`: `1.3.0`
- `androidx.test:core`: `1.7.0`
- `androidx.arch.core:core-testing`: `2.2.0`
