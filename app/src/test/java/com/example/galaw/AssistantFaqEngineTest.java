package com.example.galaw;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.ui.assistant.AssistantFaqEngine;
import java.util.Collections;
import org.junit.Test;

public class AssistantFaqEngineTest {

    @Test
    public void matchLocalFaq_answersCommonAppQuestionsWithoutApiCall() {
        assertNotNull(AssistantFaqEngine.matchLocalFaq("How do I log sets & rest timer?"));
        assertNotNull(AssistantFaqEngine.matchLocalFaq("How do +2 progress indicators work?"));
        assertNotNull(AssistantFaqEngine.matchLocalFaq("How do I switch kg / lbs?"));
        assertNotNull(AssistantFaqEngine.matchLocalFaq("How do I schedule workouts?"));
        // Personal questions should not be intercepted as generic FAQ
        assertNull(AssistantFaqEngine.matchLocalFaq("How is my workout progress trending?"));
        assertNull(AssistantFaqEngine.matchLocalFaq("What is the capital of France?"));
    }

    @Test
    public void buildCompactProgressSummary_formatsSessionsAndExercisesInSelectedUnit() {
        WorkoutSessionEntity s = new WorkoutSessionEntity();
        s.id = "sess-1";
        s.name = "FULLBODY M-1";
        s.startedAtMs = 1_798_550_000_000L;
        s.endedAtMs = 1_798_550_000_000L + 45 * 60_000L;

        LoggedSetEntity set = new LoggedSetEntity();
        set.weightKg = 60.0;
        set.reps = 8;
        set.rir = 1;
        LoggedSetWithExercise row = new LoggedSetWithExercise();
        row.set = set;
        row.exerciseName = "Dumbbell Bench Press";

        String summary = AssistantFaqEngine.buildCompactProgressSummary(
                Collections.singletonList(s),
                Collections.singletonList(row),
                false,
                "bench"
        );
        assertTrue(summary.contains("FULLBODY M-1"));
        assertTrue(summary.contains("Dumbbell Bench Press"));
        assertTrue(summary.contains("60 kg"));
        assertFalse(summary.toLowerCase().contains("cloudflare"));
    }
}
