# Galaw — Workout Tracker Specification

## 1. Product Vision & UX Direction
Galaw is an offline-first Android workout tracker designed so lifters never lose flow or data due to poor gym connectivity.
- **Familiar Layout Parity:** Screens, navigation hierarchy, workout folders, superset grouping (`1A`/`2A`), workout breakdown metrics, exercise metadata cards, popup action menus, and anatomical muscle-group diagrams follow a familiar dark workout-tracker layout (as shown in the user's reference screens) so users do not need to relearn their workflow.
- **Crimson-Red Dark Theme:** All green primary accents from the reference UI are replaced with a high-contrast crimson-red dark palette (`#0B0B0F` obsidian canvas, `#15161D` cards, `#DC2626` primary CTA & active muscle highlights, `#F87171` soft red links/badges, `#FFFFFF` text on primary buttons).
- **No Artificial Paywalls:** Features such as Alternative Exercises, Superset Grouping, Custom Exercises, and Progress Charts are fully unlocked for all users.

---

## 2. Core Features

### 2.1 Workouts Home & Folders
- **Top Brand Bar:** Drawer/menu toggle, Galaw brand mark (crimson icon + wordmark), sync/notification indicator, quick-help/status trigger.
- **Action Toolbar:** Search workouts, quick filter/smart-sort, `+` Create Workout, Folder+ Create Folder.
- **Collapsible Folders:** Users organize workout templates into folders (e.g., `FULLBODY`, `My Workouts`), reorder folders/items, and expand/collapse sections.
- **Workout Cards:** Display workout title, category/split pill (`Full Body`, `Upper`, etc.), status pill (`Edited` when modified offline/unsynced or edited from template), exercise count & estimated working set count chips (`21 exercises • ~24 sets`), overflow menu, and full-width red `Start Workout >` CTA.
- **Bottom Navigation (4 Tabs):**
  1. **Home** (Dashboard: weekly streak, recent sessions, quick start)
  2. **History & Stats** (Past sessions, volume/e1RM charts, PRs)
  3. **Workouts** (Folders, templates, workout builder — default start tab)
  4. **Exercises & Profile** (Exercise library, sync status, account, unit preferences)

### 2.2 Workout Detail & Builder
- **Header:** Back navigation, uppercase workout title, overflow menu (Rename, Duplicate, Delete, Export).
- **Workout Breakdown Card:**
  - Category/split badge (`FULL BODY`).
  - 4-column summary metrics: `Exercises`, `Working sets`, `Total reps` (range or total), `Muscle groups`.
  - Muscle summary preview (`Delts • Biceps • Abs +N more`) and `See breakdown >` action opening a full muscle-group volume & set breakdown sheet/screen.
- **Ordered Exercise List (with Superset Grouping):**
  - Left group/order badge (`1A`, `1B`, `2A`, ...) with drag-to-reorder handle.
  - Exercise title and prescription chips (`SETS 1`, `REPS 6-8`, `REST 3 MINUTES`).
  - Per-exercise overflow menu:
    - `Replace exercise`
    - `Edit Metadata`
    - `Edit Exercise`
    - `Duplicate Exercise`
    - `Group with next` / `Ungroup`
    - `Remove Exercise`
- **Sticky Bottom Bar:** Primary red `Start` button and outlined `Schedule` (day-of-week/reminder) button.

### 2.3 Exercise Metadata Configuration
- **PRESCRIPTION Card:**
  - `Sets` (target working sets count)
  - `Repetitions` (single target or rep range, e.g., `6-8`)
  - `Repetitions in reserve (RIR)` (with `Default` tag when inherited)
  - `Rest Period` (stored in seconds; displayed cleanly e.g., `3 minutes` or `90 seconds`)
  - `Tempo` (e.g., `3-0-1-0`, with `Default` tag when inherited)
- **MORE Card:**
  - `Alternative Exercises` (pick fallback equipment/exercises without paywall)
  - `Notes` (coaching cues and reminders)

### 2.4 Exercise Detail & Muscle Visualization
- **Tabs:** `Overview` | `Set History`.
- **Overview:** Exercise name, `Custom` or library category badge, concise description, **Muscle Groups** card with front (anterior) and back (posterior) vector human body diagrams highlighting **Primary** (`#DC2626`) and **Secondary** (`#991B1B`) muscles, plus **Related Exercises** list.
- **Set History:** Chronological logged sets for this exercise across sessions, showing weight, reps, RIR, estimated 1RM, and trend chart.

### 2.5 Active Workout Session & Persisted Rest Timer
- **Offline-First Logging:** Every set log (weight in `kg`, reps, RIR, completed flag, notes) writes immediately to local Room DB in milliseconds and never waits for the network.
- **Canonical Units:** Storage always uses `kg`, `metres`, `seconds`, and `epoch milliseconds`. UI converts to `lbs`/`mi` on display if user prefers imperial.
- **Persisted Rest Timer:**
  - Driven by stored epoch timestamps (`started_at_ms`, `paused_at_ms`, `accumulated_pause_ms`, `duration_sec`), never an in-memory counter.
  - Runs as an Android `ForegroundService` with ongoing notification + sound/vibration alert on completion.
  - Survives pause, resume, app kill, resume after completion (shows elapsed overtime or completed state), and device reboot (`BOOT_COMPLETED` receiver restores active timer).

### 2.6 Progress Charts & Analytics
- Exercise e1RM (Epley/Brzycki) and volume progression over time (`MPAndroidChart`).
- Weekly working sets per muscle group breakdown.

### 2.7 Multi-Device Cloud Sync & Auth (Free Tier Only)
- **Backend:** Cloudflare Workers + Cloudflare D1 (SQLite) + Cloudflare KV (rate limits, token revocation, password reset codes).
- **Auth:** Email + password signup/login; client derives `clientKey` and hashes on server with `PEPPER` and `SALT_SECRET` (never logs passwords, `clientKey`, or tokens); short-lived HS256 JWT + refresh/session rotation stored securely on device via Android Keystore / `EncryptedSharedPreferences`.
- **Sync Protocol:** Delta push/pull over HTTPS using `updated_at_ms` cursor and `is_deleted` soft-delete tombstones. User isolation enforced strictly via JWT `user_id` on every query.
- **Password Reset:** Triggered via Resend free tier (`RESEND_API_KEY`); note free-tier `onboarding@resend.dev` restriction without a paid custom domain.

### 2.8 Bundled Exercise Library (`free-exercise-db`)
- Seeded from `yuhonas/free-exercise-db` JSON text data (public domain, The Unlicense) bundled locally in `app/src/main/assets/` — zero network requirement to browse 800+ exercises.
- Vector muscle diagrams drawn natively via Android VectorDrawables/Canvas (avoiding upstream exercise photos whose copyright is not guaranteed public domain).

---

## 3. Locked Technical Stack

| Layer | Locked Choice |
|---|---|
| **Android Language** | Java (Java 11 source/target compatibility) |
| **Android UI** | XML Views + ViewBinding + Material Components (`Material3.DayNight.NoActionBar` forced dark / crimson palette) |
| **Architecture** | MVVM (`ViewModel`, `LiveData`, Repository pattern, Room single source of truth) |
| **Local Database** | AndroidX Room (`2.8.5`) with explicit Migrations (never destructive) |
| **Background Sync** | AndroidX WorkManager (`2.12.0`) |
| **Navigation** | AndroidX Navigation Fragment (`2.10.2`) + Fragment-based tabs/screens |
| **Networking** | Retrofit (`3.0.0`) + OkHttp (`5.5.1`) + Gson (`2.15.0`) |
| **Charts** | MPAndroidChart (`v3.1.0`, pure Java Views) |
| **Secure Storage** | AndroidX Security Crypto (`1.1.0`) / Keystore |
| **Cloud Backend** | Cloudflare Workers + D1 + KV (Wrangler CLI, Free Tier) |
| **Email (Reset)** | Resend REST API (Free Tier) |
