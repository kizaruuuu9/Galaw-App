package com.example.galaw.ui.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.galaw.ui.common.UnitPreferences;
import org.junit.Test;

public class ProgressDeltaCalculatorTest {

    @Test
    public void weightDeltaComputesPositiveNeutralNegativeInKgAndLbs() {
        // Previous: 60.0 kg -> +2.5 kg positive
        ProgressDeltaCalculator.DeltaResult posKg =
                ProgressDeltaCalculator.computeWeightDelta(62.5, 60.0, false);
        assertNotNull(posKg);
        assertEquals("+2.5", posKg.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.POSITIVE, posKg.sentiment);

        // No change -> neutral 0
        ProgressDeltaCalculator.DeltaResult neutralKg =
                ProgressDeltaCalculator.computeWeightDelta(60.0, 60.0, false);
        assertNotNull(neutralKg);
        assertEquals("0", neutralKg.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.NEUTRAL, neutralKg.sentiment);

        // Regression -> negative red
        ProgressDeltaCalculator.DeltaResult negKg =
                ProgressDeltaCalculator.computeWeightDelta(55.0, 60.0, false);
        assertNotNull(negKg);
        assertEquals("-5", negKg.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.NEGATIVE, negKg.sentiment);

        // Canonical conversion in lbs: prev was 100 lbs converted to kg, user enters 105 lbs -> +5
        double prevKgFrom100Lbs = UnitPreferences.toCanonicalKg(100.0, true);
        ProgressDeltaCalculator.DeltaResult posLbs =
                ProgressDeltaCalculator.computeWeightDelta(105.0, prevKgFrom100Lbs, true);
        assertNotNull(posLbs);
        assertEquals("+5", posLbs.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.POSITIVE, posLbs.sentiment);
    }

    @Test
    public void repsAndRirDeltasReturnNullWhenMissing() {
        assertNull(ProgressDeltaCalculator.computeIntDelta(null, 8));
        assertNull(ProgressDeltaCalculator.computeIntDelta(8, null));
        assertNull(ProgressDeltaCalculator.computeWeightDelta(null, 60.0, false));
        assertNull(ProgressDeltaCalculator.computeWeightDelta(60.0, 0.0, false));

        ProgressDeltaCalculator.DeltaResult repUp = ProgressDeltaCalculator.computeIntDelta(10, 8);
        assertNotNull(repUp);
        assertEquals("+2", repUp.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.POSITIVE, repUp.sentiment);

        ProgressDeltaCalculator.DeltaResult rirSame = ProgressDeltaCalculator.computeIntDelta(2, 2);
        assertNotNull(rirSame);
        assertEquals("0", rirSame.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.NEUTRAL, rirSame.sentiment);

        ProgressDeltaCalculator.DeltaResult rirDown = ProgressDeltaCalculator.computeIntDelta(1, 2);
        assertNotNull(rirDown);
        assertEquals("-1", rirDown.label);
        assertEquals(ProgressDeltaCalculator.Sentiment.NEGATIVE, rirDown.sentiment);
    }

    @Test
    public void autoLogValidationAndPreviousReferenceFormatting() {
        assertFalse(ProgressDeltaCalculator.isValidWeightAndReps(null, 8));
        assertFalse(ProgressDeltaCalculator.isValidWeightAndReps(60.0, null));
        assertFalse(ProgressDeltaCalculator.isValidWeightAndReps(60.0, 0));
        assertTrue(ProgressDeltaCalculator.isValidWeightAndReps(0.0, 8));
        assertTrue(ProgressDeltaCalculator.isValidWeightAndReps(67.0, 8));

        assertEquals("67", ProgressDeltaCalculator.formatWeightHint(67.0, false));
        assertEquals("Last: 67 kg × 8 reps • 1 RIR",
                ProgressDeltaCalculator.formatPreviousReference(67.0, 8, 1, false));
        assertEquals("Last: 67 kg × 8 reps",
                ProgressDeltaCalculator.formatPreviousReference(67.0, 8, null, false));

        // Unilateral L/R and bilateral keys stay strictly isolated
        assertEquals("ex_curl:1:L", ActiveWorkoutViewModel.setKey("ex_curl", 1, "L"));
        assertEquals("ex_curl:1:R", ActiveWorkoutViewModel.setKey("ex_curl", 1, "R"));
        assertEquals("ex_curl:1:", ActiveWorkoutViewModel.setKey("ex_curl", 1));
    }
}
