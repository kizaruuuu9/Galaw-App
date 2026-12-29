package com.example.galaw.ui.exercises;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class ExerciseFormOptionsTest {

    @Test
    public void profileOptionsMatchAllRequiredCurves() {
        assertEquals(12, ExerciseFormOptions.PROFILES.size());
        assertTrue(ExerciseFormOptions.PROFILES.containsAll(Arrays.asList(
                "Descending",
                "Eccentric Overload",
                "Flat",
                "Lengthened",
                "Matches Strength Curve",
                "Mid-Lengthened",
                "Mid-Shortened",
                "Middle",
                "Shortened",
                "Variable by Cable Angle",
                "Variable by Resistance",
                "Variable by Torque"
        )));
    }

    @Test
    public void positionOptionsMatchAllRequiredRanges() {
        assertEquals(6, ExerciseFormOptions.POSITIONS.size());
        assertEquals(Arrays.asList(
                "Shortened",
                "Mid-Shortened",
                "Midrange",
                "Mid-Lengthened",
                "Lengthened",
                "Full Range"
        ), ExerciseFormOptions.POSITIONS);
    }

    @Test
    public void formatMuscleListProducesReadableLabels() {
        assertEquals("", ExerciseFormOptions.formatMuscleList(Collections.emptyList()));
        assertEquals("Chest, Anterior Delts, Triceps", ExerciseFormOptions.formatMuscleList(
                Arrays.asList("chest", "anterior_delts", "triceps")
        ));
    }
}
