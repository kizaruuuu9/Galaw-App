package com.example.galaw.ui.stats;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StatsAndUnitsTest {

    @Test
    public void computesEpley1RmCorrectly() {
        assertEquals(100.0, StatsViewModel.computeEpley1Rm(100.0, 1), 0.001);
        assertEquals(120.0, StatsViewModel.computeEpley1Rm(100.0, 6), 0.001);
        assertEquals(0.0, StatsViewModel.computeEpley1Rm(0.0, 8), 0.001);
    }
}
