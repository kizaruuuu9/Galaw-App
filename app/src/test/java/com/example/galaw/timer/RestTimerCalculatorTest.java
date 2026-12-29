package com.example.galaw.timer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.RestTimerStateEntity;
import org.junit.Test;

public class RestTimerCalculatorTest {

    @Test
    public void countdownTracksElapsedFromStoredTimestamps() {
        long start = 1_700_000_000_000L;
        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                "user_a", "sess_1", "Bench Press", 120, start
        );

        RestTimerCalculator.TimerSnapshot after30s = RestTimerCalculator.compute(state, start + 30_000L);
        assertEquals(30_000L, after30s.elapsedMs);
        assertEquals(90_000L, after30s.remainingMs);
        assertTrue(after30s.isRunning);
        assertFalse(after30s.isCompleted);
        assertEquals("1:30", RestTimerCalculator.formatCountdown(after30s.remainingMs));
    }

    @Test
    public void pauseFreezesElapsedAndResumeAccountsForPauseDuration() {
        long start = 1_700_000_000_000L;
        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                "user_a", "sess_1", "Squat", 120, start
        );

        // Pause at t = +40s
        RestTimerCalculator.pause(state, start + 40_000L);
        RestTimerCalculator.TimerSnapshot whilePaused = RestTimerCalculator.compute(state, start + 100_000L);
        assertEquals(40_000L, whilePaused.elapsedMs);
        assertEquals(80_000L, whilePaused.remainingMs);
        assertTrue(whilePaused.isPaused);
        assertFalse(whilePaused.isRunning);

        // Resume at t = +100s (paused for 60s)
        RestTimerCalculator.resume(state, start + 100_000L);
        assertEquals(60_000L, state.accumulatedPauseMs);

        // At t = +110s, total active elapsed is 40s + 10s = 50s -> 70s remaining
        RestTimerCalculator.TimerSnapshot afterResume = RestTimerCalculator.compute(state, start + 110_000L);
        assertEquals(50_000L, afterResume.elapsedMs);
        assertEquals(70_000L, afterResume.remainingMs);
        assertTrue(afterResume.isRunning);
        assertFalse(afterResume.isCompleted);
    }

    @Test
    public void resumeAfterCompletionPreservesCompletedOvertimeState() {
        long start = 1_700_000_000_000L;
        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                "user_a", "sess_1", "Deadlift", 60, start
        );

        // Timer finished at +60s; paused at +75s (15s overtime)
        RestTimerCalculator.pause(state, start + 75_000L);
        assertEquals(1, state.isCompleted);

        // Resume 30s later at +105s
        RestTimerCalculator.resume(state, start + 105_000L);
        RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(state, start + 115_000L);
        assertTrue(snap.isCompleted);
        assertEquals(85_000L, snap.elapsedMs);
        assertEquals(-25_000L, snap.remainingMs);
        assertEquals("+0:25", RestTimerCalculator.formatCountdown(snap.remainingMs));
    }

    @Test
    public void adjustDurationUpdatesCompletionState() {
        long start = 1_700_000_000_000L;
        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                "user_a", "sess_1", "Row", 60, start
        );
        // At +65s it is complete (-5s)
        RestTimerCalculator.adjustDuration(state, 30, start + 65_000L);
        // Now 90s target -> 25s left, no longer completed
        assertEquals(0, state.isCompleted);
        RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(state, start + 65_000L);
        assertEquals(25_000L, snap.remainingMs);
        assertFalse(snap.isCompleted);
    }
}
