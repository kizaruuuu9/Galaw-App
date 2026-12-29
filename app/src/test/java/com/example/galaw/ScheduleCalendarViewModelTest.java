package com.example.galaw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.ui.schedule.ScheduleCalendarViewModel;
import java.util.Calendar;
import java.util.Collections;
import org.junit.Test;

public class ScheduleCalendarViewModelTest {

    @Test
    public void mondayBasedColumn_alignsMondayZeroToSundaySix() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, 28, 12, 0, 0); // Monday
        assertEquals(0, ScheduleCalendarViewModel.mondayBasedColumn(cal));

        cal.set(2026, Calendar.DECEMBER, 29, 12, 0, 0); // Tuesday
        assertEquals(1, ScheduleCalendarViewModel.mondayBasedColumn(cal));

        cal.set(2027, Calendar.JANUARY, 3, 12, 0, 0); // Sunday
        assertEquals(6, ScheduleCalendarViewModel.mondayBasedColumn(cal));
    }

    @Test
    public void buildMonthModel_december2026HasMondayLeadingEmptyAndCountsWorkoutsAndPlanned() {
        Calendar dec10 = Calendar.getInstance();
        dec10.set(2026, Calendar.DECEMBER, 10, 9, 0, 0);

        WorkoutSessionEntity done = new WorkoutSessionEntity();
        done.id = "s-1";
        done.startedAtMs = dec10.getTimeInMillis();
        done.endedAtMs = dec10.getTimeInMillis() + 3600_000L;

        // Schedule Wednesday (bit 2 -> 1 << 2 = 4)
        WorkoutTemplateEntity tpl = new WorkoutTemplateEntity();
        tpl.id = "tpl-1";
        tpl.name = "Full Body";
        tpl.scheduledDaysMask = 1 << 2;
        WorkoutTemplateSummary summary = new WorkoutTemplateSummary();
        summary.template = tpl;

        Calendar dec29 = Calendar.getInstance();
        dec29.set(2026, Calendar.DECEMBER, 29, 12, 0, 0);

        ScheduleCalendarViewModel.MonthModel model = ScheduleCalendarViewModel.buildMonthModel(
                2026,
                Calendar.DECEMBER,
                dec29.getTimeInMillis(),
                Collections.singletonList(done),
                Collections.singletonList(summary),
                "tpl-1"
        );

        assertEquals(1, model.leadingEmptyCells); // Dec 1, 2026 is Tuesday (col 1)
        assertEquals(31, model.daysInMonth);
        assertEquals(1, model.workoutCount);
        assertTrue(model.loggedDays.contains(10));
        // Wednesdays in Dec 2026: 2, 9, 16, 23, 30
        assertTrue(model.plannedDays.contains(2));
        assertTrue(model.plannedDays.contains(30));
        assertFalse(model.plannedDays.contains(29));
    }

    @Test
    public void formatScheduleCtaLabel_formatsTodayTomorrowAndToggleState() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, 29, 12, 0, 0);
        long today = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        long tomorrow = cal.getTimeInMillis();

        assertEquals("Schedule Today", ScheduleCalendarViewModel.formatScheduleCtaLabel(today, today, false));
        assertEquals("Unschedule Today", ScheduleCalendarViewModel.formatScheduleCtaLabel(today, today, true));
        assertEquals("Schedule Tomorrow", ScheduleCalendarViewModel.formatScheduleCtaLabel(tomorrow, today, false));
        assertEquals("Unschedule Tomorrow", ScheduleCalendarViewModel.formatScheduleCtaLabel(tomorrow, today, true));
    }
}
