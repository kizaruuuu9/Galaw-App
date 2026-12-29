package com.example.galaw.ui.session;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.data.repo.RestTimerRepository;
import com.example.galaw.data.repo.SessionRepository;
import com.example.galaw.data.repo.WorkoutRepository;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.timer.RestTimerService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class ActiveWorkoutViewModel extends AndroidViewModel {

    public static class ExerciseGroup {
        public final String exerciseId;
        public final String exerciseName;
        public final List<LoggedSetEntity> sets = new ArrayList<>();

        public ExerciseGroup(String exerciseId, String exerciseName) {
            this.exerciseId = exerciseId;
            this.exerciseName = exerciseName;
        }
    }

    private static final String PREFS_SESSION_PAUSE = "galaw_session_pause_state";

    private final SessionRepository sessionRepository;
    private final RestTimerRepository restTimerRepository;
    private final WorkoutRepository workoutRepository;
    private final SharedPreferences pausePrefs;
    private final String userId;
    private final Set<String> triggeredTimerSetIds = new HashSet<>();

    public ActiveWorkoutViewModel(@NonNull Application application) {
        super(application);
        userId = new TokenStore(application).getActiveUserId();
        sessionRepository = new SessionRepository(application);
        restTimerRepository = new RestTimerRepository(application);
        workoutRepository = new WorkoutRepository(application);
        pausePrefs = application.getSharedPreferences(PREFS_SESSION_PAUSE, Context.MODE_PRIVATE);
    }

    public String getUserId() {
        return userId;
    }

    public LiveData<WorkoutSessionEntity> observeSession(@NonNull String sessionId) {
        return sessionRepository.observeSession(sessionId, userId);
    }

    public LiveData<List<ExerciseGroup>> observeExerciseGroups(@NonNull String sessionId) {
        return Transformations.map(
                sessionRepository.observeSessionSetsWithExercise(sessionId, userId),
                ActiveWorkoutViewModel::groupSets
        );
    }

    /**
     * Strictly matches the exact same saved/created workout template (templateId) and exercise.
     * Distinct on (session.id, templateId, startedAtMs) so saving sets does not retrigger queries.
     */
    public LiveData<Map<String, LoggedSetEntity>> observePreviousSetsMap(@NonNull String sessionId) {
        LiveData<SessionKey> keyLive = Transformations.distinctUntilChanged(
                Transformations.map(observeSession(sessionId), SessionKey::from)
        );
        return Transformations.switchMap(keyLive, key -> {
            if (key == null || key.templateId == null || key.templateId.trim().isEmpty()) {
                return new MutableLiveData<>(Collections.emptyMap());
            }
            return Transformations.map(
                    sessionRepository.observePreviousTemplateSetsBefore(
                            userId, key.templateId, key.sessionId, key.startedAtMs),
                    ActiveWorkoutViewModel::indexByExerciseAndSet
            );
        });
    }

    public LiveData<Map<String, String>> observeTargetRepHints(@NonNull String sessionId) {
        LiveData<SessionKey> keyLive = Transformations.distinctUntilChanged(
                Transformations.map(observeSession(sessionId), SessionKey::from)
        );
        return Transformations.switchMap(keyLive, key -> {
            if (key == null || key.templateId == null || key.templateId.trim().isEmpty()) {
                return new MutableLiveData<>(Collections.emptyMap());
            }
            return Transformations.map(
                    workoutRepository.observeTemplateExercises(key.templateId, userId),
                    ActiveWorkoutViewModel::indexTargetRepHints
            );
        });
    }

    @NonNull
    public static String formatElapsedClock(long elapsedMs) {
        long totalSec = Math.max(0L, elapsedMs / 1000L);
        long hours = totalSec / 3600L;
        long mins = (totalSec % 3600L) / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs);
    }

    @NonNull
    private static Map<String, String> indexTargetRepHints(@Nullable List<TemplateExerciseWithDetail> items) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new HashMap<>();
        for (TemplateExerciseWithDetail row : items) {
            if (row.item == null || row.item.exerciseId == null) {
                continue;
            }
            int min = row.item.repMin;
            int max = row.item.repMax;
            if (min > 0 && max > min) {
                map.put(row.item.exerciseId, min + "-" + max);
            } else if (min > 0) {
                map.put(row.item.exerciseId, String.valueOf(min));
            }
        }
        return map;
    }

    private static final class SessionKey {
        final String sessionId;
        final String templateId;
        final long startedAtMs;

        SessionKey(String sessionId, String templateId, long startedAtMs) {
            this.sessionId = sessionId;
            this.templateId = templateId;
            this.startedAtMs = startedAtMs;
        }

        @Nullable
        static SessionKey from(@Nullable WorkoutSessionEntity session) {
            return session == null ? null : new SessionKey(session.id, session.templateId, session.startedAtMs);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SessionKey)) return false;
            SessionKey that = (SessionKey) o;
            return startedAtMs == that.startedAtMs
                    && Objects.equals(sessionId, that.sessionId)
                    && Objects.equals(templateId, that.templateId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sessionId, templateId, startedAtMs);
        }
    }

    public LiveData<RestTimerStateEntity> observeTimerState() {
        return restTimerRepository.observeState(userId);
    }

    public void saveSet(
            @NonNull LoggedSetEntity set,
            double weightKg,
            int reps,
            @Nullable Integer rir,
            boolean completed
    ) {
        set.weightKg = Math.max(0.0, weightKg);
        set.reps = Math.max(0, reps);
        set.rir = rir;
        set.isCompleted = completed ? 1 : 0;
        set.completedAtMs = completed ? System.currentTimeMillis() : null;
        sessionRepository.upsertSet(set);
    }

    public void addSet(@NonNull String sessionId, @NonNull String exerciseId) {
        sessionRepository.addSetToSession(userId, sessionId, exerciseId);
    }

    public void finishSession(@NonNull String sessionId) {
        clearPauseState(sessionId);
        RestTimerService.cancelNotificationAndStop(getApplication());
        restTimerRepository.clearAsync(userId);
        sessionRepository.finishSession(sessionId, userId);
    }

    public void discardSession(@NonNull String sessionId) {
        clearPauseState(sessionId);
        RestTimerService.cancelNotificationAndStop(getApplication());
        restTimerRepository.clearAsync(userId);
        sessionRepository.softDeleteSessionCascade(sessionId, userId);
    }

    public boolean hasTriggeredRestTimer(@NonNull String setId) {
        return triggeredTimerSetIds.contains(setId);
    }

    public void markRestTimerTriggered(@NonNull String setId) {
        triggeredTimerSetIds.add(setId);
    }

    public void resetWorkoutSets(@NonNull String sessionId) {
        clearPauseState(sessionId);
        triggeredTimerSetIds.clear();
        RestTimerService.cancelNotificationAndStop(getApplication());
        restTimerRepository.clearAsync(userId);
        sessionRepository.resetSessionWorkout(sessionId, userId);
    }

    public void reorderSessionExercises(@NonNull String sessionId, @NonNull List<String> orderedExerciseIds) {
        sessionRepository.reorderSessionExercises(sessionId, userId, orderedExerciseIds);
    }

    public LiveData<WorkoutTemplateEntity> observeTemplate(@NonNull String templateId) {
        return workoutRepository.observeTemplate(templateId, userId);
    }

    public void updateTemplateScheduleMask(@NonNull String templateId, int daysMask) {
        workoutRepository.updateScheduleMask(templateId, userId, daysMask);
    }

    public boolean isSessionPaused(@NonNull String sessionId) {
        return pausePrefs.getLong(pauseAtKey(sessionId), 0L) > 0L;
    }

    public boolean toggleSessionPaused(@NonNull String sessionId) {
        long now = System.currentTimeMillis();
        long pausedAt = pausePrefs.getLong(pauseAtKey(sessionId), 0L);
        long accumulated = pausePrefs.getLong(accumulatedKey(sessionId), 0L);
        if (pausedAt > 0L) {
            accumulated += Math.max(0L, now - pausedAt);
            pausePrefs.edit()
                    .putLong(accumulatedKey(sessionId), accumulated)
                    .putLong(pauseAtKey(sessionId), 0L)
                    .apply();
            return false;
        } else {
            pausePrefs.edit()
                    .putLong(pauseAtKey(sessionId), now)
                    .apply();
            return true;
        }
    }

    public long getEffectiveElapsedMs(@NonNull String sessionId, long startedAtMs, long nowMs) {
        long pausedAt = pausePrefs.getLong(pauseAtKey(sessionId), 0L);
        long accumulated = pausePrefs.getLong(accumulatedKey(sessionId), 0L);
        return computeElapsedMs(startedAtMs, nowMs, accumulated, pausedAt);
    }

    public static long computeElapsedMs(long startedAtMs, long nowMs, long accumulatedPausedMs, long pausedAtMs) {
        long activePause = pausedAtMs > 0L ? Math.max(0L, nowMs - pausedAtMs) : 0L;
        return Math.max(0L, nowMs - startedAtMs - Math.max(0L, accumulatedPausedMs) - activePause);
    }

    private void clearPauseState(@NonNull String sessionId) {
        pausePrefs.edit()
                .remove(pauseAtKey(sessionId))
                .remove(accumulatedKey(sessionId))
                .apply();
    }

    private String pauseAtKey(@NonNull String sessionId) {
        return userId + "_paused_at_" + sessionId;
    }

    private String accumulatedKey(@NonNull String sessionId) {
        return userId + "_accumulated_pause_" + sessionId;
    }

    @NonNull
    public static String setKey(@NonNull String exerciseId, int setIndex) {
        return setKey(exerciseId, setIndex, null);
    }

    @NonNull
    public static String setKey(@NonNull String exerciseId, int setIndex, @Nullable String side) {
        return exerciseId + ":" + setIndex + ":" + (side != null ? side : "");
    }

    @NonNull
    private static Map<String, LoggedSetEntity> indexByExerciseAndSet(List<LoggedSetEntity> prevSets) {
        if (prevSets == null || prevSets.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, LoggedSetEntity> map = new HashMap<>();
        for (LoggedSetEntity set : prevSets) {
            if (set.isCompleted == 1 && set.isDeleted == 0) {
                map.put(setKey(set.exerciseId, set.setIndex, set.side), set);
            }
        }
        return map;
    }

    @NonNull
    private static List<ExerciseGroup> groupSets(List<LoggedSetWithExercise> rows) {
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, ExerciseGroup> map = new LinkedHashMap<>();
        for (LoggedSetWithExercise row : rows) {
            ExerciseGroup group = map.get(row.set.exerciseId);
            if (group == null) {
                group = new ExerciseGroup(row.set.exerciseId, row.exerciseName);
                map.put(row.set.exerciseId, group);
            }
            group.sets.add(row.set);
        }
        return new ArrayList<>(map.values());
    }
}
