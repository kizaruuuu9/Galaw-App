package com.example.galaw.data.repo;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.dao.SessionDao;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.sync.PendingRemoteDeletesStore;
import com.example.galaw.sync.SyncManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

public class SessionRepository {

    private final AppDatabase db;
    private final SessionDao sessionDao;
    private final WorkoutDao workoutDao;
    private final ExecutorService executor;
    @Nullable
    private final Context appContext;
    @Nullable
    private final PendingRemoteDeletesStore deletesStore;

    public SessionRepository(@NonNull Context context) {
        this(
                context.getApplicationContext(),
                AppDatabase.getInstance(context),
                new PendingRemoteDeletesStore(context)
        );
    }

    public SessionRepository(@NonNull AppDatabase db) {
        this(null, db, db.sessionDao(), db.workoutDao(), AppDatabase.ioExecutor(), null);
    }

    private SessionRepository(
            @NonNull Context appContext,
            @NonNull AppDatabase db,
            @NonNull PendingRemoteDeletesStore deletesStore
    ) {
        this(appContext, db, db.sessionDao(), db.workoutDao(), AppDatabase.ioExecutor(), deletesStore);
    }

    public SessionRepository(
            @NonNull AppDatabase db,
            @NonNull SessionDao sessionDao,
            @NonNull WorkoutDao workoutDao,
            @NonNull ExecutorService executor
    ) {
        this(null, db, sessionDao, workoutDao, executor, null);
    }

    private SessionRepository(
            @Nullable Context appContext,
            @NonNull AppDatabase db,
            @NonNull SessionDao sessionDao,
            @NonNull WorkoutDao workoutDao,
            @NonNull ExecutorService executor,
            @Nullable PendingRemoteDeletesStore deletesStore
    ) {
        this.appContext = appContext;
        this.db = db;
        this.sessionDao = sessionDao;
        this.workoutDao = workoutDao;
        this.executor = executor;
        this.deletesStore = deletesStore;
    }

    public LiveData<List<WorkoutSessionEntity>> observeSessions(@NonNull String userId) {
        return sessionDao.observeSessions(userId);
    }

    public LiveData<List<WorkoutSessionEntity>> observeCompletedSessions(@NonNull String userId) {
        return sessionDao.observeCompletedSessions(userId);
    }

    public LiveData<WorkoutSessionEntity> observeSession(@NonNull String sessionId, @NonNull String userId) {
        return sessionDao.observeSession(sessionId, userId);
    }

    public LiveData<WorkoutSessionEntity> observeActiveSession(@NonNull String userId) {
        return sessionDao.observeActiveSession(userId);
    }

    public LiveData<List<LoggedSetEntity>> observeSetsForSession(
            @NonNull String sessionId,
            @NonNull String userId
    ) {
        return sessionDao.observeSetsForSession(sessionId, userId);
    }

    public LiveData<List<LoggedSetWithExercise>> observeSessionSetsWithExercise(
            @NonNull String sessionId,
            @NonNull String userId
    ) {
        return sessionDao.observeSessionSetsWithExercise(sessionId, userId);
    }

    public LiveData<List<LoggedSetWithExercise>> observeAllCompletedSetsWithExercise(@NonNull String userId) {
        return sessionDao.observeAllCompletedSetsWithExercise(userId);
    }

    public LiveData<List<LoggedSetEntity>> observeCompletedSetsForExercise(
            @NonNull String exerciseId,
            @NonNull String userId
    ) {
        return sessionDao.observeCompletedSetsForExercise(exerciseId, userId);
    }

    public LiveData<List<LoggedSetEntity>> observePreviousTemplateSetsBefore(
            @NonNull String userId,
            @NonNull String templateId,
            @NonNull String currentSessionId,
            long currentStartedAtMs
    ) {
        return sessionDao.observePreviousTemplateSetsBefore(
                userId, templateId, currentSessionId, currentStartedAtMs
        );
    }

    public LiveData<List<LoggedSetEntity>> observePreviousTemplateSets(
            @NonNull String userId,
            @NonNull String templateId,
            @NonNull String currentSessionId
    ) {
        return sessionDao.observePreviousTemplateSets(userId, templateId, currentSessionId);
    }

    public void inspectSessionLaunch(
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull LaunchCheckCallback callback
    ) {
        executor.execute(() -> {
            List<WorkoutSessionEntity> activeList = sessionDao.getActiveSessionsSync(userId);
            WorkoutSessionEntity sameTemplate = null;
            WorkoutSessionEntity otherActive = null;
            if (activeList != null) {
                for (WorkoutSessionEntity s : activeList) {
                    if (templateId != null && templateId.equals(s.templateId)) {
                        if (sameTemplate == null) {
                            sameTemplate = s;
                        }
                    } else if (otherActive == null) {
                        otherActive = s;
                    }
                }
            }
            callback.onResult(sameTemplate, otherActive);
        });
    }

    public void startOrResumeFromTemplate(
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull String fallbackName,
            @Nullable SessionStartCallback callback
    ) {
        executor.execute(() -> {
            WorkoutSessionEntity existing = templateId != null
                    ? sessionDao.getActiveSessionForTemplateSync(userId, templateId)
                    : sessionDao.getActiveSessionSync(userId);
            if (existing != null) {
                if (callback != null) {
                    callback.onSessionStarted(existing.id);
                }
                return;
            }
            String sessionId = createNewSessionSync(userId, templateId, fallbackName);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
            if (callback != null) {
                callback.onSessionStarted(sessionId);
            }
        });
    }

    public void startNewSessionFromTemplate(
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull String fallbackName,
            @Nullable SessionStartCallback callback
    ) {
        executor.execute(() -> {
            String sessionId = createNewSessionSync(userId, templateId, fallbackName);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
            if (callback != null) {
                callback.onSessionStarted(sessionId);
            }
        });
    }

    @NonNull
    private String createNewSessionSync(
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull String fallbackName
    ) {
        return db.runInTransaction(() -> {
            long now = System.currentTimeMillis();
            String sessionName = fallbackName;
            List<TemplateExerciseEntity> templateItems = new ArrayList<>();
            if (templateId != null && !templateId.isEmpty()) {
                WorkoutTemplateEntity template = workoutDao.getTemplateSync(templateId, userId);
                if (template != null) {
                    sessionName = template.name;
                }
                templateItems = workoutDao.getTemplateExercisesSync(templateId, userId);
            }

            WorkoutSessionEntity session = new WorkoutSessionEntity();
            session.id = UUID.randomUUID().toString();
            session.userId = userId;
            session.templateId = templateId;
            session.name = sessionName;
            session.startedAtMs = now;
            session.endedAtMs = null;
            session.createdAtMs = now;
            session.updatedAtMs = now;
            session.isDeleted = 0;
            session.dirty = 1;
            sessionDao.upsertSession(session);

            List<LoggedSetEntity> initialSets = new ArrayList<>();
            long orderOffset = 0;
            for (TemplateExerciseEntity te : templateItems) {
                int count = Math.max(1, te.targetSets);
                boolean unilateral = te.isUnilateral == 1;
                if (!unilateral) {
                    com.example.galaw.data.local.entity.ExerciseEntity ex =
                            db.exerciseDao().getByIdSync(te.exerciseId, userId);
                    unilateral = ex != null && ex.isUnilateral == 1;
                }
                for (int s = 0; s < count; s++) {
                    if (unilateral) {
                        initialSets.add(buildEmptySet(userId, session.id, te.exerciseId, s + 1, "L", now + (orderOffset++)));
                        initialSets.add(buildEmptySet(userId, session.id, te.exerciseId, s + 1, "R", now + (orderOffset++)));
                    } else {
                        initialSets.add(buildEmptySet(userId, session.id, te.exerciseId, s + 1, null, now + (orderOffset++)));
                    }
                }
            }
            if (!initialSets.isEmpty()) {
                sessionDao.upsertSets(initialSets);
            }
            return session.id;
        });
    }

    @NonNull
    private static LoggedSetEntity buildEmptySet(
            @NonNull String userId,
            @NonNull String sessionId,
            @NonNull String exerciseId,
            int setIndex,
            @Nullable String side,
            long createdAtMs
    ) {
        LoggedSetEntity set = new LoggedSetEntity();
        set.id = UUID.randomUUID().toString();
        set.userId = userId;
        set.sessionId = sessionId;
        set.exerciseId = exerciseId;
        set.setIndex = setIndex;
        set.side = side;
        set.weightKg = 0.0;
        set.reps = 0;
        set.rir = null;
        set.isWarmup = 0;
        set.isCompleted = 0;
        set.createdAtMs = createdAtMs;
        set.updatedAtMs = createdAtMs;
        set.isDeleted = 0;
        set.dirty = 1;
        return set;
    }

    public void addSetToSession(
            @NonNull String userId,
            @NonNull String sessionId,
            @NonNull String exerciseId
    ) {
        executor.execute(() -> {
            List<LoggedSetEntity> existing = sessionDao.getSetsForSessionSync(sessionId, userId);
            int maxIndex = 0;
            boolean unilateral = false;
            for (LoggedSetEntity item : existing) {
                if (item.exerciseId.equals(exerciseId)) {
                    if (item.setIndex > maxIndex) {
                        maxIndex = item.setIndex;
                    }
                    if (item.side != null && !item.side.isEmpty()) {
                        unilateral = true;
                    }
                }
            }
            if (!unilateral) {
                WorkoutSessionEntity session = sessionDao.getRawSessionSync(sessionId, userId);
                if (session != null && session.templateId != null) {
                    for (TemplateExerciseEntity te : workoutDao.getTemplateExercisesSync(session.templateId, userId)) {
                        if (exerciseId.equals(te.exerciseId) && te.isUnilateral == 1) {
                            unilateral = true;
                            break;
                        }
                    }
                }
            }
            if (!unilateral) {
                com.example.galaw.data.local.entity.ExerciseEntity ex =
                        db.exerciseDao().getByIdSync(exerciseId, userId);
                unilateral = ex != null && ex.isUnilateral == 1;
            }
            long now = System.currentTimeMillis();
            if (unilateral) {
                List<LoggedSetEntity> pair = new ArrayList<>();
                pair.add(buildEmptySet(userId, sessionId, exerciseId, maxIndex + 1, "L", now));
                pair.add(buildEmptySet(userId, sessionId, exerciseId, maxIndex + 1, "R", now + 1));
                sessionDao.upsertSets(pair);
            } else {
                sessionDao.upsertSet(buildEmptySet(userId, sessionId, exerciseId, maxIndex + 1, null, now));
            }
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
        });
    }

    public void upsertSet(@NonNull LoggedSetEntity set) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            if (set.id.isEmpty()) {
                set.id = UUID.randomUUID().toString();
                set.createdAtMs = now;
            }
            set.updatedAtMs = now;
            set.dirty = 1;
            sessionDao.upsertSet(set);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
        });
    }

    public void softDeleteSet(@NonNull String setId, @NonNull String userId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            if (deletesStore != null) {
                deletesStore.recordDeletedSet(userId, setId, now);
            }
            sessionDao.hardDeleteSetById(setId, userId);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
        });
    }

    public void finishSession(@NonNull String sessionId, @NonNull String userId) {
        executor.execute(() -> {
            WorkoutSessionEntity target = sessionDao.getRawSessionSync(sessionId, userId);
            if (target != null && target.isDeleted == 0 && target.endedAtMs == null) {
                long now = System.currentTimeMillis();
                target.endedAtMs = now;
                target.updatedAtMs = now;
                target.dirty = 1;
                sessionDao.upsertSession(target);
                if (appContext != null) {
                    SyncManager.triggerSyncNow(appContext);
                }
            }
        });
    }

    public void softDeleteSessionCascade(@NonNull String sessionId, @NonNull String userId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            db.runInTransaction(() -> {
                if (deletesStore != null) {
                    List<LoggedSetEntity> sets = sessionDao.getSetsForSessionSync(sessionId, userId);
                    List<String> setIds = new ArrayList<>();
                    if (sets != null) {
                        for (LoggedSetEntity s : sets) {
                            setIds.add(s.id);
                        }
                    }
                    deletesStore.recordDeletedSession(userId, sessionId, now, setIds);
                }
                sessionDao.hardDeleteSessionCascade(sessionId, userId);
                sessionDao.purgeSoftDeletedSets(userId);
                sessionDao.purgeSoftDeletedSessions(userId);
            });
            if (appContext != null) {
                SyncManager.triggerSyncNow(appContext);
            }
        });
    }

    public void resetSessionWorkout(@NonNull String sessionId, @NonNull String userId) {
        executor.execute(() -> sessionDao.resetSessionCascade(
                sessionId, userId, System.currentTimeMillis()
        ));
    }

    public void reorderSessionExercises(
            @NonNull String sessionId,
            @NonNull String userId,
            @NonNull List<String> orderedExerciseIds
    ) {
        executor.execute(() -> db.runInTransaction(() -> {
            List<LoggedSetEntity> sets = sessionDao.getSetsForSessionSync(sessionId, userId);
            if (sets == null || sets.isEmpty() || orderedExerciseIds.isEmpty()) {
                return;
            }
            java.util.Map<String, Integer> orderMap = new java.util.HashMap<>();
            for (int i = 0; i < orderedExerciseIds.size(); i++) {
                orderMap.put(orderedExerciseIds.get(i), i);
            }
            long now = System.currentTimeMillis();
            long base = now - ((long) orderedExerciseIds.size() * 10000L);
            for (LoggedSetEntity set : sets) {
                Integer idx = orderMap.get(set.exerciseId);
                int groupOrder = idx != null ? idx : orderedExerciseIds.size();
                set.createdAtMs = base + ((long) groupOrder * 1000L) + Math.max(0, set.setIndex);
                set.updatedAtMs = now;
                set.dirty = 1;
            }
            sessionDao.upsertSets(sets);
        }));
    }

    public interface SessionStartCallback {
        void onSessionStarted(@NonNull String sessionId);
    }

    public interface LaunchCheckCallback {
        void onResult(
                @Nullable WorkoutSessionEntity sameTemplateActive,
                @Nullable WorkoutSessionEntity otherActive
        );
    }
}
