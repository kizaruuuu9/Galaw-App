package com.example.galaw.ui.workouts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class WorkoutDetailBreakdownTest {

    @Test
    public void computesBreakdownMetricsCorrectly() {
        TemplateExerciseWithDetail first = new TemplateExerciseWithDetail();
        first.item = new TemplateExerciseEntity();
        first.item.targetSets = 2;
        first.item.repMin = 6;
        first.item.repMax = 8;
        first.primaryMuscles = Collections.singletonList("chest");
        first.secondaryMuscles = Arrays.asList("anterior_delts", "triceps");

        TemplateExerciseWithDetail second = new TemplateExerciseWithDetail();
        second.item = new TemplateExerciseEntity();
        second.item.targetSets = 3;
        second.item.repMin = 10;
        second.item.repMax = 12;
        second.primaryMuscles = Collections.singletonList("triceps");
        second.secondaryMuscles = Collections.emptyList();

        WorkoutDetailViewModel.BreakdownSummary summary =
                WorkoutDetailViewModel.computeBreakdown(Arrays.asList(first, second));

        assertEquals(2, summary.exerciseCount);
        assertEquals(5, summary.workingSets);
        assertEquals("42-52", summary.totalRepsLabel);
        assertEquals(3, summary.muscleGroupCount);
        assertTrue(summary.muscleSummaryLine.contains("Triceps"));
    }
}
