package com.example.galaw.ui.schedule;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.data.repo.SessionRepository;
import com.example.galaw.data.repo.WorkoutRepository;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.ui.home.HomeViewModel;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ScheduleCalendarViewModel extends AndroidViewModel {

    public static class MonthModel {
        public final int year;
        public final int monthZeroBased;
        public final String title;
        public final int leadingEmptyCells;
        public final int daysInMonth;
        public final int workoutCount;
        public final Set<Integer> loggedDays;
        public final Set<Integer> plannedDays;

        public MonthModel(
                int year,
                int monthZeroBased,
                @NonNull String title,
                int leadingEmptyCells,
                int daysInMonth,
                int workoutCount,
                @NonNull Set<Integer> loggedDays,
                @NonNull Set<Integer> plannedDays
        ) {
            this.year = year;
            this.monthZeroBased = monthZeroBased;
            this.title = title;
            this.leadingEmptyCells = leadingEmptyCells;
            this.daysInMonth = daysInMonth;
            this.workoutCount = workoutCount;
            this.loggedDays = loggedDays;
            this.plannedDays = plannedDays;
        }
    }

    private final SessionRepository sessionRepository;
    private final WorkoutRepository workoutRepository;
    private final String userId;

    public ScheduleCalendarViewModel(@NonNull Application application) {
        super(application);
        userId = new TokenStore(application).getActiveUserId();
        sessionRepository = new SessionRepository(application);
        workoutRepository = new WorkoutRepository(application);
    }

    public LiveData<List<WorkoutSessionEntity>> observeCompletedSessions() {
        return sessionRepository.observeCompletedSessions(userId);
    }

    public LiveData<List<WorkoutTemplateSummary>> observeTemplateSummaries() {
        return workoutRepository.observeTemplateSummaries(userId);
    }

    public LiveData<WorkoutTemplateEntity> observeTemplate(@NonNull String templateId) {
        return workoutRepository.observeTemplate(templateId, userId);
    }

    public void updateScheduleMask(@NonNull String templateId, int newMask) {
        workoutRepository.updateScheduleMask(templateId, userId, newMask);
    }

    public void toggleTemplateDay(@NonNull String templateId, int dayBitIndex, int currentMask) {
        int bit = 1 << dayBitIndex;
        int updated = (currentMask & bit) != 0 ? (currentMask & ~bit) : (currentMask | bit);
        workoutRepository.updateScheduleMask(templateId, userId, updated);
    }

    /**
     * Converts Calendar.DAY_OF_WEEK to a 0-based Monday..Sunday index (Mon=0 .. Sun=6).
     */
    public static int mondayBasedColumn(@NonNull Calendar cal) {
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        return (dow + 5) % 7;
    }

    @NonNull
    public static MonthModel buildMonthModel(
            int year,
            int monthZeroBased,
            long todayMs,
            @Nullable List<WorkoutSessionEntity> completedSessions,
            @Nullable List<WorkoutTemplateSummary> templates,
            @Nullable String focusedTemplateId
    ) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, monthZeroBased);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 12);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        String title = new SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.getTime());
        int leadingEmpty = mondayBasedColumn(cal);
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        Set<Integer> loggedDays = new HashSet<>();
        int workoutCount = 0;
        if (completedSessions != null) {
            Calendar sc = Calendar.getInstance();
            for (WorkoutSessionEntity s : completedSessions) {
                sc.setTimeInMillis(s.startedAtMs);
                if (sc.get(Calendar.YEAR) == year && sc.get(Calendar.MONTH) == monthZeroBased) {
                    workoutCount++;
                    loggedDays.add(sc.get(Calendar.DAY_OF_MONTH));
                }
            }
        }

        int combinedMask = 0;
        if (templates != null) {
            for (WorkoutTemplateSummary summary : templates) {
                if (focusedTemplateId == null || focusedTemplateId.equals(summary.template.id)) {
                    combinedMask |= summary.template.scheduledDaysMask;
                }
            }
        }

        Set<Integer> plannedDays = new HashSet<>();
        if (combinedMask != 0) {
            Calendar dc = Calendar.getInstance();
            dc.set(Calendar.YEAR, year);
            dc.set(Calendar.MONTH, monthZeroBased);
            dc.set(Calendar.HOUR_OF_DAY, 12);
            dc.set(Calendar.MINUTE, 0);
            dc.set(Calendar.SECOND, 0);
            dc.set(Calendar.MILLISECOND, 0);
            for (int day = 1; day <= daysInMonth; day++) {
                dc.set(Calendar.DAY_OF_MONTH, day);
                int col = mondayBasedColumn(dc);
                if ((combinedMask & (1 << col)) != 0) {
                    plannedDays.add(day);
                }
            }
        }

        return new MonthModel(year, monthZeroBased, title, leadingEmpty, daysInMonth, workoutCount, loggedDays, plannedDays);
    }

    @NonNull
    public static String formatScheduleCtaLabel(long selectedDayMs, long todayMs, boolean alreadyScheduled) {
        String action = alreadyScheduled ? "Unschedule" : "Schedule";
        if (HomeViewModel.isSameLocalDay(selectedDayMs, todayMs)) {
            return action + " Today";
        }
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(todayMs);
        cal.add(Calendar.DAY_OF_YEAR, 1);
        if (HomeViewModel.isSameLocalDay(selectedDayMs, cal.getTimeInMillis())) {
            return action + " Tomorrow";
        }
        String dayName = new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date(selectedDayMs));
        return action + " " + dayName;
    }
}
