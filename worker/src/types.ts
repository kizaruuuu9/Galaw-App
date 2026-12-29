export interface Env {
  DB: D1Database;
  KV_AUTH: KVNamespace;
  JWT_SECRET: string;
  PEPPER: string;
  SALT_SECRET: string;
  RESEND_API_KEY?: string;
  RESEND_FROM?: string;
  GOOGLE_CLIENT_ID?: string;
  GEMINI_API_KEY?: string;
}

export interface JwtPayload {
  sub: string;
  email: string;
  iat: number;
  exp: number;
}

export interface SyncRowBase {
  id: string;
  user_id?: string;
  created_at_ms: number;
  updated_at_ms: number;
  is_deleted: number;
}

export interface ExerciseRow extends SyncRowBase {
  name: string;
  category: string;
  equipment: string | null;
  instructions: string | null;
  primary_muscles_json: string;
  secondary_muscles_json: string;
  exercise_type?: string | null;
  profile?: string | null;
  position?: string | null;
  is_custom: number;
  is_unilateral?: number;
  is_alternating?: number;
  track_bodyweight?: number;
}

export interface FolderRow extends SyncRowBase {
  name: string;
  sort_order: number;
  is_expanded: number;
}

export interface TemplateRow extends SyncRowBase {
  folder_id: string | null;
  name: string;
  split_tag: string | null;
  is_edited: number;
  scheduled_days_mask: number;
  sort_order: number;
}

export interface TemplateExerciseRow extends SyncRowBase {
  template_id: string;
  exercise_id: string;
  superset_group: number;
  superset_index: number;
  sort_order: number;
  target_sets: number;
  rep_min: number;
  rep_max: number;
  target_rir: number | null;
  rest_seconds: number;
  tempo: string | null;
  alternative_exercise_ids_json: string;
  notes: string | null;
  is_unilateral?: number;
}

export interface SessionRow extends SyncRowBase {
  template_id: string | null;
  name: string;
  started_at_ms: number;
  ended_at_ms: number | null;
  notes: string | null;
}

export interface LoggedSetRow extends SyncRowBase {
  session_id: string;
  exercise_id: string;
  set_index: number;
  weight_kg: number;
  reps: number;
  distance_m: number;
  duration_sec: number;
  rir: number | null;
  is_warmup: number;
  is_completed: number;
  side?: string | null;
  completed_at_ms: number | null;
}

export interface SyncPushPayload {
  exercises?: ExerciseRow[];
  workoutFolders?: FolderRow[];
  workoutTemplates?: TemplateRow[];
  templateExercises?: TemplateExerciseRow[];
  workoutSessions?: SessionRow[];
  loggedSets?: LoggedSetRow[];
}
