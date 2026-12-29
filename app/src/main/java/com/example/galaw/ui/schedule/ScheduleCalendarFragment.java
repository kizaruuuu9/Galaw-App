package com.example.galaw.ui.schedule;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.databinding.FragmentScheduleCalendarBinding;
import com.example.galaw.databinding.ItemCalendarMonthBinding;
import com.example.galaw.ui.home.HomeViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ScheduleCalendarFragment extends Fragment {

    private static final int MONTHS_BEFORE = 3;
    private static final int MONTHS_AFTER = 9;

    private FragmentScheduleCalendarBinding binding;
    private ScheduleCalendarViewModel viewModel;
    private MonthAdapter monthAdapter;

    @Nullable
    private String focusedTemplateId;
    @Nullable
    private WorkoutTemplateEntity focusedTemplate;
    private long selectedDayMs = System.currentTimeMillis();
    private boolean yearMode = false;

    private List<WorkoutSessionEntity> completedSessions = Collections.emptyList();
    private List<WorkoutTemplateSummary> templateSummaries = Collections.emptyList();
    private final List<int[]> monthSpecs = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentScheduleCalendarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            String tid = getArguments().getString("templateId", "");
            focusedTemplateId = tid.trim().isEmpty() ? null : tid.trim();
        }
        viewModel = new ViewModelProvider(this).get(ScheduleCalendarViewModel.class);

        buildMonthSpecs();

        monthAdapter = new MonthAdapter();
        binding.rvCalendarMonths.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvCalendarMonths.setAdapter(monthAdapter);
        binding.rvCalendarMonths.scrollToPosition(MONTHS_BEFORE);

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnToday.setOnClickListener(v -> {
            selectedDayMs = System.currentTimeMillis();
            if (yearMode) {
                toggleYearMode(false);
            }
            binding.rvCalendarMonths.smoothScrollToPosition(MONTHS_BEFORE);
            renderAll();
        });
        binding.btnYearToggle.setOnClickListener(v -> toggleYearMode(!yearMode));
        binding.cardScheduleAction.setOnClickListener(v -> onScheduleCtaClicked());

        viewModel.observeCompletedSessions().observe(getViewLifecycleOwner(), sessions -> {
            completedSessions = sessions != null ? sessions : Collections.emptyList();
            renderAll();
        });

        viewModel.observeTemplateSummaries().observe(getViewLifecycleOwner(), templates -> {
            templateSummaries = templates != null ? templates : Collections.emptyList();
            renderAll();
        });

        if (focusedTemplateId != null) {
            viewModel.observeTemplate(focusedTemplateId).observe(getViewLifecycleOwner(), tpl -> {
                focusedTemplate = tpl;
                renderAll();
            });
        }

        renderAll();
    }

    private void buildMonthSpecs() {
        monthSpecs.clear();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, -MONTHS_BEFORE);
        int total = MONTHS_BEFORE + 1 + MONTHS_AFTER;
        for (int i = 0; i < total; i++) {
            monthSpecs.add(new int[]{cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)});
            cal.add(Calendar.MONTH, 1);
        }
    }

    private void toggleYearMode(boolean showYear) {
        yearMode = showYear;
        if (binding == null) {
            return;
        }
        binding.svYearOverview.setVisibility(yearMode ? View.VISIBLE : View.GONE);
        binding.rvCalendarMonths.setVisibility(yearMode ? View.GONE : View.VISIBLE);
        binding.btnYearToggle.setTextColor(ContextCompat.getColor(requireContext(),
                yearMode ? R.color.red_soft_text : R.color.text_primary));
        if (yearMode) {
            renderYearOverview();
        }
    }

    private void renderAll() {
        if (binding == null || !isAdded()) {
            return;
        }
        long todayMs = System.currentTimeMillis();
        List<ScheduleCalendarViewModel.MonthModel> models = new ArrayList<>();
        for (int[] spec : monthSpecs) {
            models.add(ScheduleCalendarViewModel.buildMonthModel(
                    spec[0], spec[1], todayMs, completedSessions, templateSummaries, focusedTemplateId));
        }
        monthAdapter.submitMonths(models, selectedDayMs, todayMs);

        if (yearMode) {
            renderYearOverview();
        }

        renderBottomScheduleCard(todayMs);
    }

    private void renderBottomScheduleCard(long todayMs) {
        int dayBit = HomeViewModel.dayBitIndex(selectedDayMs);
        String weekdayName = new SimpleDateFormat("EEEE", Locale.US).format(new Date(selectedDayMs));
        if (focusedTemplate != null) {
            boolean scheduled = (focusedTemplate.scheduledDaysMask & (1 << dayBit)) != 0;
            binding.tvScheduleActionLabel.setText(
                    ScheduleCalendarViewModel.formatScheduleCtaLabel(selectedDayMs, todayMs, scheduled));
            binding.tvScheduleActionLabel.setTextColor(ContextCompat.getColor(requireContext(),
                    scheduled ? R.color.red_soft_text : R.color.text_primary));
            binding.tvScheduleActionSub.setVisibility(View.VISIBLE);
            binding.tvScheduleActionSub.setText(String.format(Locale.US, "%s • %s",
                    focusedTemplate.name, weekdayName));
        } else {
            boolean anyScheduled = hasAnyTemplateScheduledOnBit(dayBit);
            binding.tvScheduleActionLabel.setText(
                    ScheduleCalendarViewModel.formatScheduleCtaLabel(selectedDayMs, todayMs, false));
            binding.tvScheduleActionLabel.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            binding.tvScheduleActionSub.setVisibility(View.VISIBLE);
            binding.tvScheduleActionSub.setText(anyScheduled
                    ? weekdayName + " • Tap to update workout schedule"
                    : weekdayName + " • Tap to assign workout");
        }
    }

    private boolean hasAnyTemplateScheduledOnBit(int dayBit) {
        int bit = 1 << dayBit;
        for (WorkoutTemplateSummary s : templateSummaries) {
            if ((s.template.scheduledDaysMask & bit) != 0) {
                return true;
            }
        }
        return false;
    }

    private void onScheduleCtaClicked() {
        int dayBit = HomeViewModel.dayBitIndex(selectedDayMs);
        String weekdayName = new SimpleDateFormat("EEEE", Locale.US).format(new Date(selectedDayMs));
        if (focusedTemplate != null && focusedTemplateId != null) {
            boolean currentlyScheduled = (focusedTemplate.scheduledDaysMask & (1 << dayBit)) != 0;
            viewModel.toggleTemplateDay(focusedTemplateId, dayBit, focusedTemplate.scheduledDaysMask);
            Toast.makeText(
                    requireContext(),
                    currentlyScheduled
                            ? "Removed " + weekdayName + " from " + focusedTemplate.name
                            : "Scheduled " + focusedTemplate.name + " every " + weekdayName,
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (templateSummaries.isEmpty()) {
            Toast.makeText(requireContext(), "Create a workout template first", Toast.LENGTH_SHORT).show();
            return;
        }

        final String[] names = new String[templateSummaries.size()];
        final boolean[] checked = new boolean[templateSummaries.size()];
        final int bit = 1 << dayBit;
        for (int i = 0; i < templateSummaries.size(); i++) {
            WorkoutTemplateSummary s = templateSummaries.get(i);
            names[i] = s.template.name;
            checked[i] = (s.template.scheduledDaysMask & bit) != 0;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Schedule for " + weekdayName)
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Save", (d, w) -> {
                    for (int i = 0; i < templateSummaries.size(); i++) {
                        WorkoutTemplateEntity tpl = templateSummaries.get(i).template;
                        int newMask = checked[i] ? (tpl.scheduledDaysMask | bit) : (tpl.scheduledDaysMask & ~bit);
                        if (newMask != tpl.scheduledDaysMask) {
                            viewModel.updateScheduleMask(tpl.id, newMask);
                        }
                    }
                    Toast.makeText(requireContext(), weekdayName + " schedule saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderYearOverview() {
        binding.llYearOverviewRows.removeAllViews();
        Calendar sc = Calendar.getInstance();
        sc.setTimeInMillis(selectedDayMs);
        final int displayYear = sc.get(Calendar.YEAR);
        float density = getResources().getDisplayMetrics().density;

        TextView yearHeader = new TextView(requireContext());
        yearHeader.setText(String.valueOf(displayYear));
        yearHeader.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        yearHeader.setTextSize(20f);
        yearHeader.setTypeface(null, Typeface.BOLD);
        yearHeader.setPadding(0, 0, 0, (int) (12 * density));
        binding.llYearOverviewRows.addView(yearHeader);

        long todayMs = System.currentTimeMillis();
        String[] shortMonths = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
                "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

        for (int rowIdx = 0; rowIdx < 4; rowIdx++) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = (int) (10 * density);

            for (int colIdx = 0; colIdx < 3; colIdx++) {
                final int monthIdx = rowIdx * 3 + colIdx;
                ScheduleCalendarViewModel.MonthModel mm = ScheduleCalendarViewModel.buildMonthModel(
                        displayYear, monthIdx, todayMs, completedSessions, templateSummaries, focusedTemplateId);

                LinearLayout card = new LinearLayout(requireContext());
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackgroundResource(R.drawable.bg_card_surface);
                int p = (int) (12 * density);
                card.setPadding(p, p, p, p);

                TextView tvName = new TextView(requireContext());
                tvName.setText(shortMonths[monthIdx]);
                tvName.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
                tvName.setTextSize(15f);
                tvName.setTypeface(null, Typeface.BOLD);
                card.addView(tvName);

                TextView tvCount = new TextView(requireContext());
                tvCount.setText(mm.workoutCount == 1 ? "1 workout" : mm.workoutCount + " workouts");
                tvCount.setTextColor(ContextCompat.getColor(requireContext(),
                        mm.workoutCount > 0 ? R.color.progress_positive : R.color.text_muted));
                tvCount.setTextSize(11f);
                tvCount.setPadding(0, (int) (4 * density), 0, 0);
                card.addView(tvCount);

                card.setOnClickListener(v -> jumpToMonth(displayYear, monthIdx));

                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (colIdx < 2) {
                    cardLp.setMarginEnd((int) (8 * density));
                }
                row.addView(card, cardLp);
            }
            binding.llYearOverviewRows.addView(row, rowLp);
        }
    }

    private void jumpToMonth(int year, int monthZeroBased) {
        toggleYearMode(false);
        for (int i = 0; i < monthSpecs.size(); i++) {
            int[] spec = monthSpecs.get(i);
            if (spec[0] == year && spec[1] == monthZeroBased) {
                binding.rvCalendarMonths.scrollToPosition(i);
                return;
            }
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, monthZeroBased);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        selectedDayMs = cal.getTimeInMillis();
        renderAll();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private class MonthAdapter extends RecyclerView.Adapter<MonthAdapter.MonthVH> {

        private List<ScheduleCalendarViewModel.MonthModel> items = Collections.emptyList();
        private long selectedMs;
        private long todayMs;

        void submitMonths(
                @NonNull List<ScheduleCalendarViewModel.MonthModel> list,
                long selectedMs,
                long todayMs
        ) {
            this.items = list;
            this.selectedMs = selectedMs;
            this.todayMs = todayMs;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public MonthVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new MonthVH(ItemCalendarMonthBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull MonthVH holder, int position) {
            holder.bind(items.get(position), selectedMs, todayMs);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class MonthVH extends RecyclerView.ViewHolder {
            final ItemCalendarMonthBinding mb;

            MonthVH(@NonNull ItemCalendarMonthBinding mb) {
                super(mb.getRoot());
                this.mb = mb;
            }

            void bind(@NonNull ScheduleCalendarViewModel.MonthModel model, long selectedMs, long todayMs) {
                mb.tvMonthTitle.setText(model.title);
                mb.tvMonthWorkouts.setText(model.workoutCount == 1
                        ? "1 workout"
                        : String.format(Locale.US, "%d workouts", model.workoutCount));

                mb.llMonthWeeks.removeAllViews();
                float density = mb.getRoot().getResources().getDisplayMetrics().density;
                int rowHeight = (int) (50 * density);
                int dotSize = (int) (5 * density);

                Calendar selCal = Calendar.getInstance();
                selCal.setTimeInMillis(selectedMs);
                Calendar todayCal = Calendar.getInstance();
                todayCal.setTimeInMillis(todayMs);

                int totalCells = model.leadingEmptyCells + model.daysInMonth;
                int numRows = (totalCells + 6) / 7;

                Calendar cellCal = Calendar.getInstance();
                cellCal.set(Calendar.YEAR, model.year);
                cellCal.set(Calendar.MONTH, model.monthZeroBased);
                cellCal.set(Calendar.HOUR_OF_DAY, 12);
                cellCal.set(Calendar.MINUTE, 0);
                cellCal.set(Calendar.SECOND, 0);
                cellCal.set(Calendar.MILLISECOND, 0);

                for (int r = 0; r < numRows; r++) {
                    LinearLayout weekRow = new LinearLayout(mb.getRoot().getContext());
                    weekRow.setOrientation(LinearLayout.HORIZONTAL);
                    weekRow.setBaselineAligned(false);
                    LinearLayout.LayoutParams weekLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, rowHeight);

                    for (int c = 0; c < 7; c++) {
                        int cellIdx = r * 7 + c;
                        int day = cellIdx - model.leadingEmptyCells + 1;

                        LinearLayout cell = new LinearLayout(mb.getRoot().getContext());
                        cell.setOrientation(LinearLayout.VERTICAL);
                        cell.setGravity(Gravity.CENTER);
                        LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                        int marginH = (int) (2 * density);
                        int marginV = (int) (2 * density);
                        cellLp.setMargins(marginH, marginV, marginH, marginV);

                        if (day >= 1 && day <= model.daysInMonth) {
                            cellCal.set(Calendar.DAY_OF_MONTH, day);
                            final long cellMs = cellCal.getTimeInMillis();

                            boolean isToday = model.year == todayCal.get(Calendar.YEAR)
                                    && model.monthZeroBased == todayCal.get(Calendar.MONTH)
                                    && day == todayCal.get(Calendar.DAY_OF_MONTH);
                            boolean isSelected = model.year == selCal.get(Calendar.YEAR)
                                    && model.monthZeroBased == selCal.get(Calendar.MONTH)
                                    && day == selCal.get(Calendar.DAY_OF_MONTH);

                            if (isSelected) {
                                cell.setBackgroundResource(R.drawable.bg_icon_button);
                            }

                            TextView tvDay = new TextView(mb.getRoot().getContext());
                            tvDay.setText(String.valueOf(day));
                            tvDay.setTextSize(15f);
                            tvDay.setTypeface(null, Typeface.BOLD);
                            tvDay.setGravity(Gravity.CENTER);
                            if (isToday) {
                                tvDay.setTextColor(ContextCompat.getColor(mb.getRoot().getContext(), R.color.red_soft_text));
                            } else {
                                tvDay.setTextColor(ContextCompat.getColor(mb.getRoot().getContext(), R.color.text_primary));
                            }
                            cell.addView(tvDay);

                            boolean logged = model.loggedDays.contains(day);
                            boolean planned = model.plannedDays.contains(day) && (!logged || focusedTemplateId != null);
                            LinearLayout dotsRow = new LinearLayout(mb.getRoot().getContext());
                            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
                            dotsRow.setGravity(Gravity.CENTER);
                            LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT, (int) (8 * density));
                            dotsLp.topMargin = (int) (3 * density);

                            if (logged) {
                                View dot = new View(mb.getRoot().getContext());
                                dot.setBackgroundResource(R.drawable.dot_circle);
                                dot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                        ContextCompat.getColor(mb.getRoot().getContext(), R.color.progress_positive)));
                                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
                                if (planned) {
                                    dp.setMarginEnd((int) (3 * density));
                                }
                                dotsRow.addView(dot, dp);
                            }
                            if (planned) {
                                View dot = new View(mb.getRoot().getContext());
                                dot.setBackgroundResource(R.drawable.dot_circle);
                                dot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                        ContextCompat.getColor(mb.getRoot().getContext(), R.color.red_soft_text)));
                                dotsRow.addView(dot, new LinearLayout.LayoutParams(dotSize, dotSize));
                            }
                            cell.addView(dotsRow, dotsLp);

                            cell.setOnClickListener(v -> {
                                selectedDayMs = cellMs;
                                renderAll();
                            });
                        }
                        weekRow.addView(cell, cellLp);
                    }
                    mb.llMonthWeeks.addView(weekRow, weekLp);
                }
            }
        }
    }
}
