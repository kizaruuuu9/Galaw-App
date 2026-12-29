package com.example.galaw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.timer.RestTimerService;
import com.example.galaw.ui.home.HomeViewModel;
import com.example.galaw.ui.session.ActiveWorkoutViewModel;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class HomeTrainingSummaryTest {

    private static final long ONE_DAY_MS = 24L * 60L * 60L * 1000L;

    @Test
    public void buildTrainingState_prefersLiveSessionToday() {
        long now = 1_798_550_000_000L;
        WorkoutSessionEntity active = new WorkoutSessionEntity();
        active.id = "s-live";
        active.name = "FULLBODY M-1";
        active.startedAtMs = now - 60_000L;

        LoggedSetEntity s1 = makeSet("set-1", "s-live", "ex-1", 1, 60.0, 8, 1);
        LoggedSetEntity s2 = makeSet("set-2", "s-live", "ex-1", 2, 60.0, 8, 0);

        HomeViewModel.TrainingCardState state = HomeViewModel.buildTrainingState(
                now, now, active, Arrays.asList(s1, s2),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
        );

        assertEquals(HomeViewModel.TrainingMode.LIVE, state.mode);
        assertEquals("FULLBODY M-1", state.title);
        assertEquals(1, state.completedSets);
        assertEquals(2, state.targetSets);
    }

    @Test
    public void buildTrainingState_doneSessionComparesStrictlyByTemplateId() {
        long today = 1_798_550_000_000L;
        long yesterday = today - ONE_DAY_MS;
        long lastWeek = today - 7L * ONE_DAY_MS;

        WorkoutSessionEntity prevSame = new WorkoutSessionEntity();
        prevSame.id = "s-prev";
        prevSame.templateId = "tpl-1";
        prevSame.name = "FULLBODY M-1";
        prevSame.startedAtMs = lastWeek;
        prevSame.endedAtMs = lastWeek + 60 * 60_000L;

        WorkoutSessionEntity otherTemplate = new WorkoutSessionEntity();
        otherTemplate.id = "s-other";
        otherTemplate.templateId = "tpl-2";
        otherTemplate.name = "UPPER A";
        otherTemplate.startedAtMs = lastWeek + ONE_DAY_MS;
        otherTemplate.endedAtMs = lastWeek + ONE_DAY_MS + 45 * 60_000L;

        WorkoutSessionEntity yestSession = new WorkoutSessionEntity();
        yestSession.id = "s-yest";
        yestSession.templateId = "tpl-1";
        yestSession.name = "FULLBODY M-1";
        yestSession.startedAtMs = yesterday;
        yestSession.endedAtMs = yesterday + 160 * 60_000L;

        List<LoggedSetWithExercise> sets = Arrays.asList(
                wrap(makeSet("p1", "s-prev", "ex-1", 1, 100.0, 10, 1), lastWeek),
                wrap(makeSet("o1", "s-other", "ex-2", 1, 200.0, 10, 1), lastWeek + ONE_DAY_MS),
                wrap(makeSet("y1", "s-yest", "ex-1", 1, 90.0, 10, 1), yesterday),
                wrap(makeSet("y2", "s-yest", "ex-2", 1, 50.0, 8, 1), yesterday)
        );

        HomeViewModel.TrainingCardState state = HomeViewModel.buildTrainingState(
                yesterday, today, null, null,
                Arrays.asList(yestSession, otherTemplate, prevSame),
                sets,
                Collections.emptyList()
        );

        assertEquals(HomeViewModel.TrainingMode.DONE, state.mode);
        assertTrue(state.hasPreviousSameTemplate);
        assertEquals(2, state.completedSets);
        assertEquals(1, state.setsDelta); // 2 sets vs 1 set in prevSame (ignores s-other!)
        assertEquals(300.0, state.volumeDeltaKg, 0.01); // 1300 - 1000
        assertEquals(160L, state.durationMinutes);
        assertEquals(2, state.exerciseCount);
    }

    @Test
    public void buildTrainingState_scheduledDayMatchesBitmask() {
        long dayMs = 1_798_550_000_000L;
        int bit = HomeViewModel.dayBitIndex(dayMs);

        WorkoutTemplateEntity tpl = new WorkoutTemplateEntity();
        tpl.id = "tpl-sched";
        tpl.name = "Push Day";
        tpl.splitTag = "PUSH";
        tpl.scheduledDaysMask = 1 << bit;

        WorkoutTemplateSummary summary = new WorkoutTemplateSummary();
        summary.template = tpl;
        summary.exerciseCount = 5;
        summary.totalSets = 16;

        HomeViewModel.TrainingCardState state = HomeViewModel.buildTrainingState(
                dayMs, dayMs, null, null,
                Collections.emptyList(), Collections.emptyList(),
                Collections.singletonList(summary)
        );

        assertEquals(HomeViewModel.TrainingMode.SCHEDULED, state.mode);
        assertEquals("Push Day", state.title);
        assertEquals(16, state.targetSets);
    }

    @Test
    public void formatCompactVolume_respectsKgAndLbs() {
        assertEquals("12.4K kg", HomeViewModel.formatCompactVolume(12400.0, false));
        assertEquals("500 kg", HomeViewModel.formatCompactVolume(500.0, false));
        assertFalse(HomeViewModel.formatCompactVolume(1000.0, true).contains("kg"));
    }

    @Test
    public void activeSessionPauseMath_freezesDuringPauseAndExcludesAccumulatedPause() {
        long start = 10_000L;
        long pausedAt = 70_000L; // 60s elapsed
        assertEquals(60_000L, ActiveWorkoutViewModel.computeElapsedMs(start, 100_000L, 0L, pausedAt));
        // Resumed after 30s pause, now 20s later -> total wall 110s - 30s pause = 80s
        assertEquals(80_000L, ActiveWorkoutViewModel.computeElapsedMs(start, 120_000L, 30_000L, 0L));

        assertEquals("00:00:00", ActiveWorkoutViewModel.formatElapsedClock(0L));
        assertEquals("01:46:10", ActiveWorkoutViewModel.formatElapsedClock((106L * 60L + 10L) * 1000L));
    }

    @Test
    public void restTimerNotificationId_isPositiveConstant() {
        assertTrue(RestTimerService.NOTIFICATION_ID > 0);
    }

    private static LoggedSetEntity makeSet(
            String id, String sessionId, String exId, int idx, double kg, int reps, int done
    ) {
        LoggedSetEntity s = new LoggedSetEntity();
        s.id = id;
        s.sessionId = sessionId;
        s.exerciseId = exId;
        s.setIndex = idx;
        s.weightKg = kg;
        s.reps = reps;
        s.isCompleted = done;
        return s;
    }

    private static LoggedSetWithExercise wrap(LoggedSetEntity set, long sessionStart) {
        LoggedSetWithExercise row = new LoggedSetWithExercise();
        row.set = set;
        row.exerciseName = "Bench Press";
        row.sessionStartedAtMs = sessionStart;
        return row;
    }
}
