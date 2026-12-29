package com.example.galaw.ui.home;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.data.repo.SessionRepository;
import com.example.galaw.data.repo.WorkoutRepository;
import com.example.galaw.sync.TokenStore;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomeViewModel extends AndroidViewModel {

    public enum TrainingMode {
        LIVE,
        DONE,
        SCHEDULED,
        REST
    }

    public static class TrainingCardState {
        public final TrainingMode mode;
        @Nullable
        public final String sessionId;
        @Nullable
        public final String templateId;
        @NonNull
        public final String title;
        public final int completedSets;
        public final int targetSets;
        public final double totalVolumeKg;
        public final long durationMinutes;
        public final int exerciseCount;
        public final boolean hasPreviousSameTemplate;
        public final int setsDelta;
        public final double volumeDeltaKg;
        @Nullable
        public final String splitTag;

        public TrainingCardState(
                @NonNull TrainingMode mode,
                @Nullable String sessionId,
                @Nullable String templateId,
                @NonNull String title,
                int completedSets,
                int targetSets,
                double totalVolumeKg,
                long durationMinutes,
                int exerciseCount,
                boolean hasPreviousSameTemplate,
                int setsDelta,
                double volumeDeltaKg,
                @Nullable String splitTag
        ) {
            this.mode = mode;
            this.sessionId = sessionId;
            this.templateId = templateId;
            this.title = title;
            this.completedSets = completedSets;
            this.targetSets = targetSets;
            this.totalVolumeKg = totalVolumeKg;
            this.durationMinutes = durationMinutes;
            this.exerciseCount = exerciseCount;
            this.hasPreviousSameTemplate = hasPreviousSameTemplate;
            this.setsDelta = setsDelta;
            this.volumeDeltaKg = volumeDeltaKg;
            this.splitTag = splitTag;
        }
    }

    private final SessionRepository sessionRepository;
    private final WorkoutRepository workoutRepository;
    private final HomeMetricsPreferences metricsPrefs;
    private final String userId;

    public HomeViewModel(@NonNull Application application) {
        super(application);
        userId = new TokenStore(application).getActiveUserId();
        sessionRepository = new SessionRepository(application);
        workoutRepository = new WorkoutRepository(application);
        metricsPrefs = new HomeMetricsPreferences(application, userId);
    }

    @NonNull
    public HomeMetricsPreferences getMetricsPrefs() {
        return metricsPrefs;
    }

    public LiveData<WorkoutSessionEntity> observeActiveSession() {
        return sessionRepository.observeActiveSession(userId);
    }

    public LiveData<List<LoggedSetEntity>> observeActiveSessionSets(@NonNull String sessionId) {
        return sessionRepository.observeSetsForSession(sessionId, userId);
    }

    public LiveData<List<WorkoutSessionEntity>> observeCompletedSessions() {
        return sessionRepository.observeCompletedSessions(userId);
    }

    public LiveData<List<LoggedSetWithExercise>> observeAllCompletedSets() {
        return sessionRepository.observeAllCompletedSetsWithExercise(userId);
    }

    public LiveData<List<WorkoutTemplateSummary>> observeTemplateSummaries() {
        return workoutRepository.observeTemplateSummaries(userId);
    }

    public void startTemplateSession(
            @NonNull String templateId,
            @NonNull String templateName,
            @NonNull SessionRepository.SessionStartCallback callback
    ) {
        sessionRepository.startOrResumeFromTemplate(userId, templateId, templateName, callback);
    }

    public void startFreestyleSession(@NonNull SessionRepository.SessionStartCallback callback) {
        sessionRepository.startOrResumeFromTemplate(userId, null, "Freestyle Workout", callback);
    }

    public void scheduleTemplateOnDay(@NonNull String templateId, int dayBitIndex, int currentMask) {
        workoutRepository.updateScheduleMask(templateId, userId, currentMask | (1 << dayBitIndex));
    }

    public static int dayBitIndex(long epochMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(epochMs);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        // WorkoutDetailFragment uses Mon=0..Sun=6
        switch (dow) {
            case Calendar.MONDAY:
                return 0;
            case Calendar.TUESDAY:
                return 1;
            case Calendar.WEDNESDAY:
                return 2;
            case Calendar.THURSDAY:
                return 3;
            case Calendar.FRIDAY:
                return 4;
            case Calendar.SATURDAY:
                return 5;
            case Calendar.SUNDAY:
            default:
                return 6;
        }
    }

    public static boolean isSameLocalDay(long aMs, long bMs) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(aMs);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(bMs);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    @NonNull
    public static String formatCompactVolume(double volumeKg, boolean useLbs) {
        double val = com.example.galaw.ui.common.UnitPreferences.toDisplayWeight(volumeKg, useLbs);
        String unit = com.example.galaw.ui.common.UnitPreferences.weightUnitLabel(useLbs);
        if (val >= 1000.0) {
            return String.format(Locale.US, "%.1fK %s", val / 1000.0, unit);
        }
        return String.format(Locale.US, "%.0f %s", val, unit);
    }

    @Nullable
    public static String resolveDaySplitTag(
            long dayMs,
            @Nullable WorkoutSessionEntity activeSession,
            @Nullable List<WorkoutSessionEntity> completedSessions,
            @Nullable List<WorkoutTemplateSummary> templates
    ) {
        if (activeSession != null && isSameLocalDay(dayMs, activeSession.startedAtMs)) {
            return extractSplitTag(activeSession.templateId, activeSession.name, templates);
        }
        if (completedSessions != null) {
            for (WorkoutSessionEntity s : completedSessions) {
                if (isSameLocalDay(dayMs, s.startedAtMs)) {
                    return extractSplitTag(s.templateId, s.name, templates);
                }
            }
        }
        if (templates != null) {
            int bit = 1 << dayBitIndex(dayMs);
            for (WorkoutTemplateSummary summary : templates) {
                if ((summary.template.scheduledDaysMask & bit) != 0) {
                    if (summary.template.splitTag != null && !summary.template.splitTag.trim().isEmpty()) {
                        return summary.template.splitTag.trim().toUpperCase(Locale.US);
                    }
                    return abbreviateSplit(summary.template.name);
                }
            }
        }
        return null;
    }

    @NonNull
    public static TrainingCardState buildTrainingState(
            long selectedDayMs,
            long todayMs,
            @Nullable WorkoutSessionEntity activeSession,
            @Nullable List<LoggedSetEntity> activeSets,
            @Nullable List<WorkoutSessionEntity> completedSessions,
            @Nullable List<LoggedSetWithExercise> allCompletedSets,
            @Nullable List<WorkoutTemplateSummary> templates
    ) {
        // 1. LIVE active session if viewing today or the day the active session started
        if (activeSession != null
                && (isSameLocalDay(selectedDayMs, todayMs) || isSameLocalDay(selectedDayMs, activeSession.startedAtMs))) {
            int done = 0;
            int total = 0;
            if (activeSets != null) {
                total = activeSets.size();
                for (LoggedSetEntity s : activeSets) {
                    if (s.isCompleted == 1) {
                        done++;
                    }
                }
            }
            return new TrainingCardState(
                    TrainingMode.LIVE,
                    activeSession.id,
                    activeSession.templateId,
                    activeSession.name,
                    done,
                    Math.max(total, done),
                    0.0,
                    Math.max(0L, (todayMs - activeSession.startedAtMs) / 60000L),
                    0,
                    false,
                    0,
                    0.0,
                    null
            );
        }

        // 2. DONE completed session on selected day
        WorkoutSessionEntity daySession = null;
        if (completedSessions != null) {
            for (WorkoutSessionEntity s : completedSessions) {
                if (isSameLocalDay(selectedDayMs, s.startedAtMs)) {
                    daySession = s;
                    break;
                }
            }
        }
        if (daySession != null) {
            int setsCount = 0;
            double volumeKg = 0.0;
            Set<String> exercises = new HashSet<>();
            if (allCompletedSets != null) {
                for (LoggedSetWithExercise row : allCompletedSets) {
                    if (daySession.id.equals(row.set.sessionId) && row.set.isCompleted == 1) {
                        setsCount++;
                        volumeKg += Math.max(0.0, row.set.weightKg) * Math.max(0, row.set.reps);
                        exercises.add(row.set.exerciseId);
                    }
                }
            }
            long endMs = daySession.endedAtMs != null ? daySession.endedAtMs : daySession.startedAtMs;
            long durationMin = Math.max(1L, (endMs - daySession.startedAtMs) / 60000L);

            // Strict previous session match by exact same templateId
            boolean hasPrev = false;
            int prevSetsCount = 0;
            double prevVolumeKg = 0.0;
            if (daySession.templateId != null && !daySession.templateId.trim().isEmpty() && completedSessions != null) {
                WorkoutSessionEntity prevSession = null;
                for (WorkoutSessionEntity candidate : completedSessions) {
                    if (!candidate.id.equals(daySession.id)
                            && daySession.templateId.equals(candidate.templateId)
                            && candidate.startedAtMs < daySession.startedAtMs) {
                        if (prevSession == null || candidate.startedAtMs > prevSession.startedAtMs) {
                            prevSession = candidate;
                        }
                    }
                }
                if (prevSession != null) {
                    hasPrev = true;
                    if (allCompletedSets != null) {
                        for (LoggedSetWithExercise row : allCompletedSets) {
                            if (prevSession.id.equals(row.set.sessionId) && row.set.isCompleted == 1) {
                                prevSetsCount++;
                                prevVolumeKg += Math.max(0.0, row.set.weightKg) * Math.max(0, row.set.reps);
                            }
                        }
                    }
                }
            }

            return new TrainingCardState(
                    TrainingMode.DONE,
                    daySession.id,
                    daySession.templateId,
                    daySession.name,
                    setsCount,
                    setsCount,
                    volumeKg,
                    durationMin,
                    exercises.size(),
                    hasPrev,
                    setsCount - prevSetsCount,
                    volumeKg - prevVolumeKg,
                    null
            );
        }

        // 3. Scheduled template for that day of week
        if (templates != null) {
            int bit = 1 << dayBitIndex(selectedDayMs);
            for (WorkoutTemplateSummary summary : templates) {
                if ((summary.template.scheduledDaysMask & bit) != 0) {
                    return new TrainingCardState(
                            TrainingMode.SCHEDULED,
                            null,
                            summary.template.id,
                            summary.template.name,
                            0,
                            summary.totalSets,
                            0.0,
                            0L,
                            summary.exerciseCount,
                            false,
                            0,
                            0.0,
                            summary.template.splitTag
                    );
                }
            }
        }

        return new TrainingCardState(
                TrainingMode.REST,
                null,
                null,
                "No session logged",
                0,
                0,
                0.0,
                0L,
                0,
                false,
                0,
                0.0,
                null
        );
    }

    @Nullable
    private static String extractSplitTag(
            @Nullable String templateId,
            @NonNull String sessionName,
            @Nullable List<WorkoutTemplateSummary> templates
    ) {
        if (templateId != null && templates != null) {
            for (WorkoutTemplateSummary summary : templates) {
                if (templateId.equals(summary.template.id)
                        && summary.template.splitTag != null
                        && !summary.template.splitTag.trim().isEmpty()) {
                    return summary.template.splitTag.trim().toUpperCase(Locale.US);
                }
            }
        }
        return abbreviateSplit(sessionName);
    }

    @NonNull
    private static String abbreviateSplit(@NonNull String name) {
        String upper = name.trim().toUpperCase(Locale.US);
        if (upper.contains("FULL")) {
            return "FULL BODY";
        }
        String[] parts = upper.split("\\s+");
        return parts.length > 0 && !parts[0].isEmpty() ? parts[0] : "WORKOUT";
    }
}
