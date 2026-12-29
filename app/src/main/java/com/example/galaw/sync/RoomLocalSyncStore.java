package com.example.galaw.sync;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.Converters;
import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.dao.SessionDao;
import com.example.galaw.data.local.dao.SyncMetadataDao;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.SyncMetadataEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.remote.dto.SyncDtos;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RoomLocalSyncStore implements SyncEngine.LocalSyncStore {

    private final AppDatabase db;
    private final ExerciseDao exerciseDao;
    private final WorkoutDao workoutDao;
    private final SessionDao sessionDao;
    private final SyncMetadataDao syncMetadataDao;
    @Nullable
    private final PendingRemoteDeletesStore deletesStore;

    public RoomLocalSyncStore(@NonNull AppDatabase db) {
        this(null, db);
    }

    public RoomLocalSyncStore(@Nullable Context context, @NonNull AppDatabase db) {
        this.db = db;
        this.exerciseDao = db.exerciseDao();
        this.workoutDao = db.workoutDao();
        this.sessionDao = db.sessionDao();
        this.syncMetadataDao = db.syncMetadataDao();
        this.deletesStore = context != null ? new PendingRemoteDeletesStore(context) : null;
    }

    public static void migrateGuestDataToUser(
            @NonNull AppDatabase db,
            @NonNull String guestUserId,
            @NonNull String realUserId
    ) {
        if (guestUserId.equals(realUserId)) {
            return;
        }
        db.runInTransaction(() -> {
            db.exerciseDao().reassignUser(guestUserId, realUserId);
            db.workoutDao().reassignFoldersUser(guestUserId, realUserId);
            db.workoutDao().reassignTemplatesUser(guestUserId, realUserId);
            db.workoutDao().reassignTemplateExercisesUser(guestUserId, realUserId);
            db.sessionDao().reassignSessionsUser(guestUserId, realUserId);
            db.sessionDao().reassignSetsUser(guestUserId, realUserId);
        });
    }

    @NonNull
    @Override
    public SyncDtos.PushRequest collectDirty(@NonNull String userId) {
        SyncDtos.PushRequest req = new SyncDtos.PushRequest();
        for (ExerciseEntity e : exerciseDao.getDirtyForUser(userId)) {
            SyncDtos.ExerciseDto dto = new SyncDtos.ExerciseDto();
            dto.id = e.id;
            dto.user_id = userId;
            dto.name = e.name;
            dto.category = e.category;
            dto.equipment = e.equipment;
            dto.instructions = e.instructions;
            dto.primary_muscles_json = Converters.fromStringList(e.primaryMuscles);
            dto.secondary_muscles_json = Converters.fromStringList(e.secondaryMuscles);
            dto.exercise_type = e.exerciseType;
            dto.profile = e.profile;
            dto.position = e.position;
            dto.is_custom = e.isCustom;
            dto.is_unilateral = e.isUnilateral;
            dto.is_alternating = e.isAlternating;
            dto.track_bodyweight = e.trackBodyweight;
            dto.created_at_ms = e.createdAtMs;
            dto.updated_at_ms = e.updatedAtMs;
            dto.is_deleted = e.isDeleted;
            req.exercises.add(dto);
        }
        for (WorkoutFolderEntity f : workoutDao.getDirtyFolders(userId)) {
            SyncDtos.FolderDto dto = new SyncDtos.FolderDto();
            dto.id = f.id;
            dto.user_id = userId;
            dto.name = f.name;
            dto.sort_order = f.sortOrder;
            dto.is_expanded = f.isExpanded;
            dto.created_at_ms = f.createdAtMs;
            dto.updated_at_ms = f.updatedAtMs;
            dto.is_deleted = f.isDeleted;
            req.workoutFolders.add(dto);
        }
        for (WorkoutTemplateEntity t : workoutDao.getDirtyTemplates(userId)) {
            SyncDtos.TemplateDto dto = new SyncDtos.TemplateDto();
            dto.id = t.id;
            dto.user_id = userId;
            dto.folder_id = t.folderId;
            dto.name = t.name;
            dto.split_tag = t.splitTag;
            dto.is_edited = t.isEdited;
            dto.scheduled_days_mask = t.scheduledDaysMask;
            dto.sort_order = t.sortOrder;
            dto.created_at_ms = t.createdAtMs;
            dto.updated_at_ms = t.updatedAtMs;
            dto.is_deleted = t.isDeleted;
            req.workoutTemplates.add(dto);
        }
        for (TemplateExerciseEntity te : workoutDao.getDirtyTemplateExercises(userId)) {
            SyncDtos.TemplateExerciseDto dto = new SyncDtos.TemplateExerciseDto();
            dto.id = te.id;
            dto.user_id = userId;
            dto.template_id = te.templateId;
            dto.exercise_id = te.exerciseId;
            dto.superset_group = te.supersetGroup;
            dto.superset_index = te.supersetIndex;
            dto.sort_order = te.sortOrder;
            dto.target_sets = te.targetSets;
            dto.rep_min = te.repMin;
            dto.rep_max = te.repMax;
            dto.target_rir = te.targetRir;
            dto.rest_seconds = te.restSeconds;
            dto.tempo = te.tempo;
            dto.alternative_exercise_ids_json = Converters.fromStringList(te.alternativeExerciseIds);
            dto.notes = te.notes;
            dto.is_unilateral = te.isUnilateral;
            dto.created_at_ms = te.createdAtMs;
            dto.updated_at_ms = te.updatedAtMs;
            dto.is_deleted = te.isDeleted;
            req.templateExercises.add(dto);
        }
        Set<String> seenSessionIds = new HashSet<>();
        for (WorkoutSessionEntity s : sessionDao.getDirtySessions(userId)) {
            SyncDtos.SessionDto dto = new SyncDtos.SessionDto();
            dto.id = s.id;
            dto.user_id = userId;
            dto.template_id = s.templateId;
            dto.name = s.name;
            dto.started_at_ms = s.startedAtMs;
            dto.ended_at_ms = s.endedAtMs;
            dto.notes = s.notes;
            dto.created_at_ms = s.createdAtMs;
            dto.updated_at_ms = s.updatedAtMs;
            dto.is_deleted = s.isDeleted;
            req.workoutSessions.add(dto);
            seenSessionIds.add(s.id);
        }
        if (deletesStore != null) {
            for (Map.Entry<String, Long> entry : deletesStore.getPendingDeletedSessions(userId).entrySet()) {
                if (!seenSessionIds.contains(entry.getKey())) {
                    SyncDtos.SessionDto dto = new SyncDtos.SessionDto();
                    dto.id = entry.getKey();
                    dto.user_id = userId;
                    dto.name = "Deleted";
                    dto.started_at_ms = entry.getValue();
                    dto.created_at_ms = entry.getValue();
                    dto.updated_at_ms = entry.getValue();
                    dto.is_deleted = 1;
                    req.workoutSessions.add(dto);
                }
            }
        }
        Set<String> seenSetIds = new HashSet<>();
        for (LoggedSetEntity ls : sessionDao.getDirtySets(userId)) {
            SyncDtos.LoggedSetDto dto = new SyncDtos.LoggedSetDto();
            dto.id = ls.id;
            dto.user_id = userId;
            dto.session_id = ls.sessionId;
            dto.exercise_id = ls.exerciseId;
            dto.set_index = ls.setIndex;
            dto.weight_kg = ls.weightKg;
            dto.reps = ls.reps;
            dto.distance_m = ls.distanceM;
            dto.duration_sec = ls.durationSec;
            dto.rir = ls.rir;
            dto.is_warmup = ls.isWarmup;
            dto.is_completed = ls.isCompleted;
            dto.side = ls.side;
            dto.completed_at_ms = ls.completedAtMs;
            dto.created_at_ms = ls.createdAtMs;
            dto.updated_at_ms = ls.updatedAtMs;
            dto.is_deleted = ls.isDeleted;
            req.loggedSets.add(dto);
            seenSetIds.add(ls.id);
        }
        if (deletesStore != null) {
            for (Map.Entry<String, Long> entry : deletesStore.getPendingDeletedSets(userId).entrySet()) {
                if (!seenSetIds.contains(entry.getKey())) {
                    SyncDtos.LoggedSetDto dto = new SyncDtos.LoggedSetDto();
                    dto.id = entry.getKey();
                    dto.user_id = userId;
                    dto.session_id = "";
                    dto.exercise_id = "";
                    dto.set_index = 1;
                    dto.created_at_ms = entry.getValue();
                    dto.updated_at_ms = entry.getValue();
                    dto.is_deleted = 1;
                    req.loggedSets.add(dto);
                }
            }
        }
        return req;
    }

    @Override
    public void markAcceptedSynced(@NonNull String userId, @NonNull List<String> acceptedIds) {
        if (acceptedIds.isEmpty()) {
            return;
        }
        db.runInTransaction(() -> {
            exerciseDao.markSynced(acceptedIds, userId);
            workoutDao.markFoldersSynced(acceptedIds, userId);
            workoutDao.markTemplatesSynced(acceptedIds, userId);
            workoutDao.markTemplateExercisesSynced(acceptedIds, userId);
            sessionDao.markSessionsSynced(acceptedIds, userId);
            sessionDao.markSetsSynced(acceptedIds, userId);
            sessionDao.purgeSoftDeletedSets(userId);
            sessionDao.purgeSoftDeletedSessions(userId);
        });
        if (deletesStore != null) {
            deletesStore.markAccepted(userId, acceptedIds);
        }
    }

    @Override
    public long getPullCursorMs(@NonNull String userId) {
        SyncMetadataEntity meta = syncMetadataDao.getForUser(userId);
        return meta != null ? meta.lastPullCursorMs : 0L;
    }

    @Override
    public void applyPulledAndAdvanceCursor(
            @NonNull String userId,
            @NonNull SyncDtos.PullResponse response,
            long syncedAtMs
    ) {
        db.runInTransaction(() -> {
            if (response.exercises != null) {
                for (SyncDtos.ExerciseDto dto : response.exercises) {
                    ExerciseEntity existing = exerciseDao.getRawForUserSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        ExerciseEntity e = new ExerciseEntity();
                        e.id = dto.id;
                        e.userId = userId;
                        e.name = dto.name;
                        e.category = dto.category;
                        e.equipment = dto.equipment;
                        e.instructions = dto.instructions;
                        e.primaryMuscles = Converters.toStringList(dto.primary_muscles_json);
                        e.secondaryMuscles = Converters.toStringList(dto.secondary_muscles_json);
                        e.exerciseType = dto.exercise_type;
                        e.profile = dto.profile;
                        e.position = dto.position;
                        e.isCustom = dto.is_custom;
                        e.isUnilateral = dto.is_unilateral;
                        e.isAlternating = dto.is_alternating;
                        e.trackBodyweight = dto.track_bodyweight;
                        e.createdAtMs = dto.created_at_ms;
                        e.updatedAtMs = dto.updated_at_ms;
                        e.isDeleted = dto.is_deleted;
                        e.dirty = 0;
                        exerciseDao.upsert(e);
                    }
                }
            }
            if (response.workoutFolders != null) {
                for (SyncDtos.FolderDto dto : response.workoutFolders) {
                    WorkoutFolderEntity existing = workoutDao.getRawFolderSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        WorkoutFolderEntity f = new WorkoutFolderEntity();
                        f.id = dto.id;
                        f.userId = userId;
                        f.name = dto.name;
                        f.sortOrder = dto.sort_order;
                        f.isExpanded = dto.is_expanded;
                        f.createdAtMs = dto.created_at_ms;
                        f.updatedAtMs = dto.updated_at_ms;
                        f.isDeleted = dto.is_deleted;
                        f.dirty = 0;
                        workoutDao.upsertFolder(f);
                    }
                }
            }
            if (response.workoutTemplates != null) {
                for (SyncDtos.TemplateDto dto : response.workoutTemplates) {
                    WorkoutTemplateEntity existing = workoutDao.getRawTemplateSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        WorkoutTemplateEntity t = new WorkoutTemplateEntity();
                        t.id = dto.id;
                        t.userId = userId;
                        t.folderId = dto.folder_id;
                        t.name = dto.name;
                        t.splitTag = dto.split_tag;
                        t.isEdited = dto.is_edited;
                        t.scheduledDaysMask = dto.scheduled_days_mask;
                        t.sortOrder = dto.sort_order;
                        t.createdAtMs = dto.created_at_ms;
                        t.updatedAtMs = dto.updated_at_ms;
                        t.isDeleted = dto.is_deleted;
                        t.dirty = 0;
                        workoutDao.upsertTemplate(t);
                    }
                }
            }
            if (response.templateExercises != null) {
                for (SyncDtos.TemplateExerciseDto dto : response.templateExercises) {
                    TemplateExerciseEntity existing = workoutDao.getRawTemplateExerciseSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        TemplateExerciseEntity te = new TemplateExerciseEntity();
                        te.id = dto.id;
                        te.userId = userId;
                        te.templateId = dto.template_id;
                        te.exerciseId = dto.exercise_id;
                        te.supersetGroup = dto.superset_group;
                        te.supersetIndex = dto.superset_index;
                        te.sortOrder = dto.sort_order;
                        te.targetSets = dto.target_sets;
                        te.repMin = dto.rep_min;
                        te.repMax = dto.rep_max;
                        te.targetRir = dto.target_rir;
                        te.restSeconds = dto.rest_seconds;
                        te.tempo = dto.tempo;
                        te.alternativeExerciseIds = Converters.toStringList(dto.alternative_exercise_ids_json);
                        te.notes = dto.notes;
                        te.isUnilateral = dto.is_unilateral;
                        te.createdAtMs = dto.created_at_ms;
                        te.updatedAtMs = dto.updated_at_ms;
                        te.isDeleted = dto.is_deleted;
                        te.dirty = 0;
                        workoutDao.upsertTemplateExercise(te);
                    }
                }
            }
            if (response.workoutSessions != null) {
                for (SyncDtos.SessionDto dto : response.workoutSessions) {
                    WorkoutSessionEntity existing = sessionDao.getRawSessionSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        if (dto.is_deleted == 1) {
                            sessionDao.hardDeleteSessionCascade(dto.id, userId);
                        } else {
                            WorkoutSessionEntity s = new WorkoutSessionEntity();
                            s.id = dto.id;
                            s.userId = userId;
                            s.templateId = dto.template_id;
                            s.name = dto.name;
                            s.startedAtMs = dto.started_at_ms;
                            s.endedAtMs = dto.ended_at_ms;
                            s.notes = dto.notes;
                            s.createdAtMs = dto.created_at_ms;
                            s.updatedAtMs = dto.updated_at_ms;
                            s.isDeleted = 0;
                            s.dirty = 0;
                            sessionDao.upsertSession(s);
                        }
                    }
                }
            }
            if (response.loggedSets != null) {
                for (SyncDtos.LoggedSetDto dto : response.loggedSets) {
                    LoggedSetEntity existing = sessionDao.getRawSetSync(dto.id, userId);
                    if (shouldApplyRemote(existing != null ? existing.updatedAtMs : -1L, dto.updated_at_ms, dto.is_deleted)) {
                        if (dto.is_deleted == 1) {
                            sessionDao.hardDeleteSetById(dto.id, userId);
                        } else {
                            LoggedSetEntity ls = new LoggedSetEntity();
                            ls.id = dto.id;
                            ls.userId = userId;
                            ls.sessionId = dto.session_id;
                            ls.exerciseId = dto.exercise_id;
                            ls.setIndex = dto.set_index;
                            ls.weightKg = dto.weight_kg;
                            ls.reps = dto.reps;
                            ls.distanceM = dto.distance_m;
                            ls.durationSec = dto.duration_sec;
                            ls.rir = dto.rir;
                            ls.isWarmup = dto.is_warmup;
                            ls.isCompleted = dto.is_completed;
                            ls.side = dto.side;
                            ls.completedAtMs = dto.completed_at_ms;
                            ls.createdAtMs = dto.created_at_ms;
                            ls.updatedAtMs = dto.updated_at_ms;
                            ls.isDeleted = 0;
                            ls.dirty = 0;
                            sessionDao.upsertSet(ls);
                        }
                    }
                }
            }

            SyncMetadataEntity meta = syncMetadataDao.getForUser(userId);
            if (meta == null) {
                meta = new SyncMetadataEntity();
                meta.userId = userId;
            }
            meta.lastPullCursorMs = Math.max(meta.lastPullCursorMs, response.cursorMs);
            meta.lastSyncAtMs = syncedAtMs;
            syncMetadataDao.upsert(meta);
        });
    }

    public static boolean shouldApplyRemote(long localUpdatedAtMs, long remoteUpdatedAtMs, int remoteIsDeleted) {
        if (localUpdatedAtMs < 0L) {
            return true;
        }
        if (remoteUpdatedAtMs > localUpdatedAtMs) {
            return true;
        }
        return remoteUpdatedAtMs == localUpdatedAtMs && remoteIsDeleted == 1;
    }
}
