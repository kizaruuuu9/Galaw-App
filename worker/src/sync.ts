import { jsonResponse } from "./auth";
import type {
  Env,
  ExerciseRow,
  FolderRow,
  LoggedSetRow,
  SessionRow,
  SyncPushPayload,
  SyncRowBase,
  TemplateExerciseRow,
  TemplateRow,
} from "./types";

function shouldAcceptIncoming(
  existing: { user_id: string; updated_at_ms: number; is_deleted: number } | null,
  incoming: SyncRowBase,
  authUserId: string
): { allowed: boolean; ownershipViolation: boolean } {
  if (!existing) {
    return { allowed: true, ownershipViolation: false };
  }
  if (existing.user_id !== authUserId) {
    return { allowed: false, ownershipViolation: true };
  }
  if (incoming.updated_at_ms > existing.updated_at_ms) {
    return { allowed: true, ownershipViolation: false };
  }
  if (incoming.updated_at_ms === existing.updated_at_ms && incoming.is_deleted === 1) {
    return { allowed: true, ownershipViolation: false };
  }
  return { allowed: false, ownershipViolation: false };
}

async function getExistingMeta(db: D1Database, table: string, id: string) {
  return db
    .prepare(`SELECT user_id, updated_at_ms, is_deleted FROM ${table} WHERE id = ? LIMIT 1`)
    .bind(id)
    .first<{ user_id: string; updated_at_ms: number; is_deleted: number }>();
}

export async function handleSyncPush(
  request: Request,
  env: Env,
  userId: string
): Promise<Response> {
  const payload = (await request.json().catch(() => null)) as SyncPushPayload | null;
  if (!payload || typeof payload !== "object") {
    return jsonResponse({ error: "Invalid sync payload" }, 400);
  }

  const acceptedIds: string[] = [];
  const rejectedIds: string[] = [];

  for (const row of payload.exercises ?? []) {
    if (row.is_custom === 0 || (typeof row.id === "string" && row.id.startsWith("fedb_"))) {
      rejectedIds.push(row.id);
      continue;
    }
    const existing = await getExistingMeta(env.DB, "exercises", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      await upsertExercise(env.DB, row, userId);
    }
    acceptedIds.push(row.id);
  }

  for (const row of payload.workoutFolders ?? []) {
    const existing = await getExistingMeta(env.DB, "workout_folders", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      await upsertFolder(env.DB, row, userId);
    }
    acceptedIds.push(row.id);
  }

  for (const row of payload.workoutTemplates ?? []) {
    if (row.folder_id) {
      const folderMeta = await getExistingMeta(env.DB, "workout_folders", row.folder_id);
      if (folderMeta && folderMeta.user_id !== userId) {
        rejectedIds.push(row.id);
        continue;
      }
    }
    const existing = await getExistingMeta(env.DB, "workout_templates", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      await upsertTemplate(env.DB, row, userId);
    }
    acceptedIds.push(row.id);
  }

  for (const row of payload.templateExercises ?? []) {
    const tplMeta = await getExistingMeta(env.DB, "workout_templates", row.template_id);
    if (tplMeta && tplMeta.user_id !== userId) {
      rejectedIds.push(row.id);
      continue;
    }
    const existing = await getExistingMeta(env.DB, "template_exercises", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      await upsertTemplateExercise(env.DB, row, userId);
    }
    acceptedIds.push(row.id);
  }

  for (const row of payload.workoutSessions ?? []) {
    const existing = await getExistingMeta(env.DB, "workout_sessions", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      if (row.is_deleted === 1) {
        await hardDeleteSession(env.DB, row.id, userId);
      } else {
        await upsertSession(env.DB, row, userId);
      }
    }
    acceptedIds.push(row.id);
  }

  for (const row of payload.loggedSets ?? []) {
    if (row.is_deleted !== 1 && row.session_id) {
      const sessMeta = await getExistingMeta(env.DB, "workout_sessions", row.session_id);
      if (sessMeta && sessMeta.user_id !== userId) {
        rejectedIds.push(row.id);
        continue;
      }
    }
    const existing = await getExistingMeta(env.DB, "logged_sets", row.id);
    const check = shouldAcceptIncoming(existing, row, userId);
    if (check.ownershipViolation) {
      rejectedIds.push(row.id);
      continue;
    }
    if (check.allowed) {
      if (row.is_deleted === 1) {
        await hardDeleteLoggedSet(env.DB, row.id, userId);
      } else {
        await upsertLoggedSet(env.DB, row, userId);
      }
    }
    acceptedIds.push(row.id);
  }

  if (rejectedIds.length > 0 && acceptedIds.length === 0) {
    return jsonResponse({ error: "Access denied: cross-user ownership violation", acceptedIds, rejectedIds }, 403);
  }

  return jsonResponse({
    acceptedIds,
    rejectedIds,
    serverTimeMs: Date.now(),
  });
}

export async function handleSyncPull(
  request: Request,
  env: Env,
  userId: string
): Promise<Response> {
  const url = new URL(request.url);
  const sinceRaw = url.searchParams.get("since") || "0";
  const since = Math.max(0, Number(sinceRaw) || 0);

  const [exercises, folders, templates, templateExercises, sessions, loggedSets] = await Promise.all([
    env.DB.prepare("SELECT * FROM exercises WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<ExerciseRow>(),
    env.DB.prepare("SELECT * FROM workout_folders WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<FolderRow>(),
    env.DB.prepare("SELECT * FROM workout_templates WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<TemplateRow>(),
    env.DB.prepare("SELECT * FROM template_exercises WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<TemplateExerciseRow>(),
    env.DB.prepare("SELECT * FROM workout_sessions WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<SessionRow>(),
    env.DB.prepare("SELECT * FROM logged_sets WHERE user_id = ? AND updated_at_ms > ?")
      .bind(userId, since)
      .all<LoggedSetRow>(),
  ]);

  let maxUpdated = since;
  const allRows: SyncRowBase[] = [
    ...exercises.results,
    ...folders.results,
    ...templates.results,
    ...templateExercises.results,
    ...sessions.results,
    ...loggedSets.results,
  ];
  for (const r of allRows) {
    if (r.updated_at_ms > maxUpdated) {
      maxUpdated = r.updated_at_ms;
    }
  }

  return jsonResponse({
    cursorMs: maxUpdated,
    exercises: exercises.results,
    workoutFolders: folders.results,
    workoutTemplates: templates.results,
    templateExercises: templateExercises.results,
    workoutSessions: sessions.results,
    loggedSets: loggedSets.results,
  });
}

async function upsertExercise(db: D1Database, r: ExerciseRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO exercises (id, user_id, name, category, equipment, instructions, primary_muscles_json, secondary_muscles_json, exercise_type, profile, position, is_custom, is_unilateral, is_alternating, track_bodyweight, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         name=excluded.name, category=excluded.category, equipment=excluded.equipment,
         instructions=excluded.instructions, primary_muscles_json=excluded.primary_muscles_json,
         secondary_muscles_json=excluded.secondary_muscles_json,
         exercise_type=excluded.exercise_type, profile=excluded.profile, position=excluded.position,
         is_custom=excluded.is_custom, is_unilateral=excluded.is_unilateral,
         is_alternating=excluded.is_alternating, track_bodyweight=excluded.track_bodyweight,
         updated_at_ms=excluded.updated_at_ms, is_deleted=excluded.is_deleted
       WHERE exercises.user_id = excluded.user_id`
    )
    .bind(
      r.id,
      userId,
      r.name,
      r.category,
      r.equipment ?? null,
      r.instructions ?? null,
      r.primary_muscles_json ?? "[]",
      r.secondary_muscles_json ?? "[]",
      r.exercise_type ?? null,
      r.profile ?? null,
      r.position ?? null,
      1,
      r.is_unilateral ?? 0,
      r.is_alternating ?? 0,
      r.track_bodyweight ?? 0,
      r.created_at_ms,
      r.updated_at_ms,
      r.is_deleted ?? 0
    )
    .run();
}

async function upsertFolder(db: D1Database, r: FolderRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO workout_folders (id, user_id, name, sort_order, is_expanded, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         name=excluded.name, sort_order=excluded.sort_order, is_expanded=excluded.is_expanded,
         updated_at_ms=excluded.updated_at_ms, is_deleted=excluded.is_deleted
       WHERE workout_folders.user_id = excluded.user_id`
    )
    .bind(r.id, userId, r.name, r.sort_order ?? 0, r.is_expanded ?? 1, r.created_at_ms, r.updated_at_ms, r.is_deleted ?? 0)
    .run();
}

async function upsertTemplate(db: D1Database, r: TemplateRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO workout_templates (id, user_id, folder_id, name, split_tag, is_edited, scheduled_days_mask, sort_order, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         folder_id=excluded.folder_id, name=excluded.name, split_tag=excluded.split_tag,
         is_edited=excluded.is_edited, scheduled_days_mask=excluded.scheduled_days_mask,
         sort_order=excluded.sort_order, updated_at_ms=excluded.updated_at_ms, is_deleted=excluded.is_deleted
       WHERE workout_templates.user_id = excluded.user_id`
    )
    .bind(
      r.id,
      userId,
      r.folder_id ?? null,
      r.name,
      r.split_tag ?? null,
      r.is_edited ?? 0,
      r.scheduled_days_mask ?? 0,
      r.sort_order ?? 0,
      r.created_at_ms,
      r.updated_at_ms,
      r.is_deleted ?? 0
    )
    .run();
}

async function upsertTemplateExercise(db: D1Database, r: TemplateExerciseRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO template_exercises (id, user_id, template_id, exercise_id, superset_group, superset_index, sort_order, target_sets, rep_min, rep_max, target_rir, rest_seconds, tempo, alternative_exercise_ids_json, notes, is_unilateral, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         template_id=excluded.template_id, exercise_id=excluded.exercise_id,
         superset_group=excluded.superset_group, superset_index=excluded.superset_index,
         sort_order=excluded.sort_order, target_sets=excluded.target_sets,
         rep_min=excluded.rep_min, rep_max=excluded.rep_max, target_rir=excluded.target_rir,
         rest_seconds=excluded.rest_seconds, tempo=excluded.tempo,
         alternative_exercise_ids_json=excluded.alternative_exercise_ids_json,
         notes=excluded.notes, is_unilateral=excluded.is_unilateral,
         updated_at_ms=excluded.updated_at_ms, is_deleted=excluded.is_deleted
       WHERE template_exercises.user_id = excluded.user_id`
    )
    .bind(
      r.id,
      userId,
      r.template_id,
      r.exercise_id,
      r.superset_group ?? 1,
      r.superset_index ?? 0,
      r.sort_order ?? 0,
      r.target_sets ?? 3,
      r.rep_min ?? 8,
      r.rep_max ?? 12,
      r.target_rir ?? null,
      r.rest_seconds ?? 120,
      r.tempo ?? null,
      r.alternative_exercise_ids_json ?? "[]",
      r.notes ?? null,
      r.is_unilateral ?? 0,
      r.created_at_ms,
      r.updated_at_ms,
      r.is_deleted ?? 0
    )
    .run();
}

async function upsertSession(db: D1Database, r: SessionRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO workout_sessions (id, user_id, template_id, name, started_at_ms, ended_at_ms, notes, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         template_id=excluded.template_id, name=excluded.name,
         started_at_ms=excluded.started_at_ms, ended_at_ms=excluded.ended_at_ms,
         notes=excluded.notes, updated_at_ms=excluded.updated_at_ms, is_deleted=excluded.is_deleted
       WHERE workout_sessions.user_id = excluded.user_id`
    )
    .bind(
      r.id,
      userId,
      r.template_id ?? null,
      r.name,
      r.started_at_ms,
      r.ended_at_ms ?? null,
      r.notes ?? null,
      r.created_at_ms,
      r.updated_at_ms,
      r.is_deleted ?? 0
    )
    .run();
}

async function hardDeleteSession(db: D1Database, sessionId: string, userId: string) {
  await db
    .prepare("DELETE FROM logged_sets WHERE session_id = ? AND user_id = ?")
    .bind(sessionId, userId)
    .run();
  await db
    .prepare("DELETE FROM workout_sessions WHERE id = ? AND user_id = ?")
    .bind(sessionId, userId)
    .run();
}

async function hardDeleteLoggedSet(db: D1Database, setId: string, userId: string) {
  await db
    .prepare("DELETE FROM logged_sets WHERE id = ? AND user_id = ?")
    .bind(setId, userId)
    .run();
}

async function upsertLoggedSet(db: D1Database, r: LoggedSetRow, userId: string) {
  await db
    .prepare(
      `INSERT INTO logged_sets (id, user_id, session_id, exercise_id, set_index, weight_kg, reps, distance_m, duration_sec, rir, is_warmup, is_completed, side, completed_at_ms, created_at_ms, updated_at_ms, is_deleted)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         session_id=excluded.session_id, exercise_id=excluded.exercise_id,
         set_index=excluded.set_index, weight_kg=excluded.weight_kg, reps=excluded.reps,
         distance_m=excluded.distance_m, duration_sec=excluded.duration_sec, rir=excluded.rir,
         is_warmup=excluded.is_warmup, is_completed=excluded.is_completed, side=excluded.side,
         completed_at_ms=excluded.completed_at_ms, updated_at_ms=excluded.updated_at_ms,
         is_deleted=excluded.is_deleted
       WHERE logged_sets.user_id = excluded.user_id`
    )
    .bind(
      r.id,
      userId,
      r.session_id,
      r.exercise_id,
      r.set_index,
      r.weight_kg ?? 0,
      r.reps ?? 0,
      r.distance_m ?? 0,
      r.duration_sec ?? 0,
      r.rir ?? null,
      r.is_warmup ?? 0,
      r.is_completed ?? 0,
      r.side ?? null,
      r.completed_at_ms ?? null,
      r.created_at_ms,
      r.updated_at_ms,
      r.is_deleted ?? 0
    )
    .run();
}
