package com.example.galaw.timer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import java.util.Locale;

/**
 * Pure epoch-timestamp rest timer math. Never stores an in-memory tick counter;
 * all elapsed, remaining, and overtime values derive from stored timestamps.
 */
public final class RestTimerCalculator {

    public static final class TimerSnapshot {
        public final long elapsedMs;
        public final long remainingMs;
        public final boolean isRunning;
        public final boolean isPaused;
        public final boolean isCompleted;

        public TimerSnapshot(
                long elapsedMs,
                long remainingMs,
                boolean isRunning,
                boolean isPaused,
                boolean isCompleted
        ) {
            this.elapsedMs = elapsedMs;
            this.remainingMs = remainingMs;
            this.isRunning = isRunning;
            this.isPaused = isPaused;
            this.isCompleted = isCompleted;
        }
    }

    private RestTimerCalculator() {
    }

    @NonNull
    public static RestTimerStateEntity createStarted(
            @NonNull String userId,
            @Nullable String sessionId,
            @Nullable String exerciseName,
            int durationSec,
            long nowMs
    ) {
        RestTimerStateEntity state = new RestTimerStateEntity();
        state.id = 1;
        state.userId = userId;
        state.sessionId = sessionId;
        state.exerciseName = exerciseName;
        state.durationSec = Math.max(0, durationSec);
        state.startedAtMs = nowMs;
        state.pausedAtMs = null;
        state.accumulatedPauseMs = 0L;
        state.isRunning = 1;
        state.isCompleted = state.durationSec == 0 ? 1 : 0;
        return state;
    }

    @NonNull
    public static TimerSnapshot compute(@NonNull RestTimerStateEntity state, long nowMs) {
        long effectiveNow = state.pausedAtMs != null ? state.pausedAtMs : nowMs;
        long elapsedMs = Math.max(0L, effectiveNow - state.startedAtMs - state.accumulatedPauseMs);
        long targetMs = Math.max(0L, state.durationSec) * 1000L;
        long remainingMs = targetMs - elapsedMs;
        boolean paused = state.pausedAtMs != null;
        boolean running = state.isRunning == 1 && !paused;
        boolean completed = state.isCompleted == 1 || remainingMs <= 0L;
        return new TimerSnapshot(elapsedMs, remainingMs, running, paused, completed);
    }

    @NonNull
    public static RestTimerStateEntity pause(@NonNull RestTimerStateEntity state, long nowMs) {
        if (state.pausedAtMs == null) {
            state.pausedAtMs = nowMs;
        }
        state.isRunning = 0;
        if (compute(state, nowMs).remainingMs <= 0L) {
            state.isCompleted = 1;
        }
        return state;
    }

    @NonNull
    public static RestTimerStateEntity resume(@NonNull RestTimerStateEntity state, long nowMs) {
        if (state.pausedAtMs != null) {
            long pauseDelta = Math.max(0L, nowMs - state.pausedAtMs);
            state.accumulatedPauseMs += pauseDelta;
            state.pausedAtMs = null;
        }
        state.isRunning = 1;
        if (compute(state, nowMs).remainingMs <= 0L) {
            state.isCompleted = 1;
        }
        return state;
    }

    @NonNull
    public static RestTimerStateEntity adjustDuration(@NonNull RestTimerStateEntity state, int deltaSec, long nowMs) {
        state.durationSec = Math.max(0, state.durationSec + deltaSec);
        TimerSnapshot snap = compute(state, nowMs);
        state.isCompleted = snap.remainingMs <= 0L ? 1 : 0;
        return state;
    }

    @NonNull
    public static String formatCountdown(long remainingMs) {
        boolean overtime = remainingMs < 0L;
        long absSec = Math.abs(remainingMs) / 1000L;
        if (!overtime && remainingMs > 0L && remainingMs % 1000L > 0L) {
            absSec += 1L;
        }
        long mins = absSec / 60L;
        long secs = absSec % 60L;
        String base = String.format(Locale.US, "%d:%02d", mins, secs);
        return overtime ? "+" + base : base;
    }
}
