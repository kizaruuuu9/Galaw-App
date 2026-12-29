package com.example.galaw.ui.common;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FormatUtilsTest {

    @Test
    public void formatsSupersetCodes() {
        assertEquals("1A", FormatUtils.formatSupersetCode(1, 0));
        assertEquals("1B", FormatUtils.formatSupersetCode(1, 1));
        assertEquals("5A", FormatUtils.formatSupersetCode(5, 0));
    }

    @Test
    public void formatsRestDurations() {
        assertEquals("3 minutes", FormatUtils.formatRestDuration(180));
        assertEquals("1 minute", FormatUtils.formatRestDuration(60));
        assertEquals("1m 30s", FormatUtils.formatRestDuration(90));
        assertEquals("45 seconds", FormatUtils.formatRestDuration(45));
        assertEquals("REST 3 MINUTES", FormatUtils.formatRestChip(180));
    }

    @Test
    public void formatsRepRanges() {
        assertEquals("6-8", FormatUtils.formatRepRange(6, 8));
        assertEquals("10", FormatUtils.formatRepRange(10, 10));
    }
}
