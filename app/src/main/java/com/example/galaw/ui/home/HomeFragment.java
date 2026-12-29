package com.example.galaw.ui.home;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.databinding.FragmentHomeBinding;
import com.example.galaw.ui.common.DrawerHost;
import com.example.galaw.ui.common.UnitPreferences;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;

    private long selectedDayMs = System.currentTimeMillis();
    private WorkoutSessionEntity activeSession;
    private List<LoggedSetEntity> activeSets = Collections.emptyList();
    private List<WorkoutSessionEntity> completedSessions = Collections.emptyList();
    private List<LoggedSetWithExercise> allCompletedSets = Collections.emptyList();
    private List<WorkoutTemplateSummary> templateSummaries = Collections.emptyList();

    private String observedActiveSessionId;
    private LiveData<List<LoggedSetEntity>> activeSetsLiveData;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        binding.btnMenu.setOnClickListener(v -> DrawerHost.open(this));
        binding.btnNotifications.setOnClickListener(v ->
                Toast.makeText(requireContext(), "No unread notifications", Toast.LENGTH_SHORT).show());
        binding.btnChatQuick.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.authFragment));
        binding.btnToday.setOnClickListener(v -> {
            selectedDayMs = System.currentTimeMillis();
            renderAll();
        });

        binding.cardSteps.setOnClickListener(v -> showStepsDialog());
        binding.cardGoals.setOnClickListener(v -> showGoalsDialog());
        binding.cardCardio.setOnClickListener(v -> showCardioDialog());
        binding.btnScheduleCardio.setOnClickListener(v -> showCardioDialog());
        binding.btnBrowseWorkouts.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.workoutsFragment));

        viewModel.observeActiveSession().observe(getViewLifecycleOwner(), active -> {
            activeSession = active;
            if (active != null) {
                if (!active.id.equals(observedActiveSessionId)) {
                    observedActiveSessionId = active.id;
                    if (activeSetsLiveData != null) {
                        activeSetsLiveData.removeObservers(getViewLifecycleOwner());
                    }
                    activeSetsLiveData = viewModel.observeActiveSessionSets(active.id);
                    activeSetsLiveData.observe(getViewLifecycleOwner(), sets -> {
                        activeSets = sets != null ? sets : Collections.emptyList();
                        renderAll();
                    });
                }
            } else {
                observedActiveSessionId = null;
                activeSets = Collections.emptyList();
                if (activeSetsLiveData != null) {
                    activeSetsLiveData.removeObservers(getViewLifecycleOwner());
                    activeSetsLiveData = null;
                }
            }
            renderAll();
        });

        viewModel.observeCompletedSessions().observe(getViewLifecycleOwner(), sessions -> {
            completedSessions = sessions != null ? sessions : Collections.emptyList();
            renderAll();
        });

        viewModel.observeAllCompletedSets().observe(getViewLifecycleOwner(), sets -> {
            allCompletedSets = sets != null ? sets : Collections.emptyList();
            renderAll();
        });

        viewModel.observeTemplateSummaries().observe(getViewLifecycleOwner(), templates -> {
            templateSummaries = templates != null ? templates : Collections.emptyList();
            renderAll();
        });

        com.example.galaw.ui.common.UnitPreferences.observeIsLbs(requireContext())
                .observe(getViewLifecycleOwner(), useLbs -> renderAll());

        renderAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderAll();
    }

    private void renderAll() {
        if (binding == null || !isAdded()) {
            return;
        }
        renderHeaderAndStrip();
        renderTrainingCard();
        renderDashboardCards();
    }

    private void renderHeaderAndStrip() {
        long todayMs = System.currentTimeMillis();
        SimpleDateFormat headerFmt = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US);
        binding.tvSelectedDate.setText(headerFmt.format(new Date(selectedDayMs)));

        boolean viewingToday = HomeViewModel.isSameLocalDay(selectedDayMs, todayMs);
        binding.btnToday.setTextColor(ContextCompat.getColor(requireContext(),
                viewingToday ? R.color.red_soft_text : R.color.text_primary));

        binding.llWeekStrip.removeAllViews();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(todayMs);
        cal.add(Calendar.DAY_OF_YEAR, -3);

        float density = getResources().getDisplayMetrics().density;
        int vPad = (int) (8 * density);
        for (int i = 0; i < 7; i++) {
            final long dayMs = cal.getTimeInMillis();
            int dayNum = cal.get(Calendar.DAY_OF_MONTH);
            boolean selected = HomeViewModel.isSameLocalDay(dayMs, selectedDayMs);
            boolean isToday = HomeViewModel.isSameLocalDay(dayMs, todayMs);
            String splitTag = HomeViewModel.resolveDaySplitTag(
                    dayMs, activeSession, completedSessions, templateSummaries);

            LinearLayout cell = new LinearLayout(requireContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding((int) (2 * density), vPad, (int) (2 * density), vPad);
            if (selected) {
                cell.setBackgroundResource(R.drawable.bg_icon_button);
            }

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(String.valueOf(dayNum));
            tvNum.setTextSize(15f);
            tvNum.setTypeface(null, android.graphics.Typeface.BOLD);
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.text_primary : (isToday ? R.color.red_soft_text : R.color.text_secondary)));
            cell.addView(tvNum);

            TextView tvTag = new TextView(requireContext());
            tvTag.setTextSize(8f);
            tvTag.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTag.setGravity(Gravity.CENTER);
            tvTag.setMaxLines(1);
            if (splitTag != null) {
                tvTag.setText(splitTag);
                tvTag.setVisibility(View.VISIBLE);
                tvTag.setTextColor(ContextCompat.getColor(requireContext(),
                        selected || isToday ? R.color.red_soft_text : R.color.progress_positive));
            } else {
                tvTag.setText(" ");
                tvTag.setVisibility(View.INVISIBLE);
            }
            cell.addView(tvTag);

            cell.setOnClickListener(v -> {
                selectedDayMs = dayMs;
                renderAll();
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            binding.llWeekStrip.addView(cell, lp);
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
    }

    private void renderTrainingCard() {
        long todayMs = System.currentTimeMillis();
        boolean useLbs = UnitPreferences.isLbs(requireContext());
        HomeViewModel.TrainingCardState state = HomeViewModel.buildTrainingState(
                selectedDayMs,
                todayMs,
                activeSession,
                activeSets,
                completedSessions,
                allCompletedSets,
                templateSummaries
        );

        binding.tvTrainingTitle.setText(state.title);
        binding.llTrainingLive.setVisibility(View.GONE);
        binding.llTrainingDone.setVisibility(View.GONE);
        binding.llTrainingIdle.setVisibility(View.GONE);

        if (state.mode == HomeViewModel.TrainingMode.LIVE && state.sessionId != null) {
            binding.tvTrainingBadge.setText("LIVE");
            binding.tvTrainingBadge.setBackgroundResource(R.drawable.bg_badge_red);
            binding.tvTrainingBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.red_soft_text));

            binding.llTrainingLive.setVisibility(View.VISIBLE);
            binding.tvLiveCompletedSets.setText(String.valueOf(state.completedSets));
            binding.tvLiveTargetSets.setText(String.format(Locale.US, "/ %d sets", state.targetSets));
            int pct = state.targetSets > 0 ? (int) Math.round(100.0 * state.completedSets / state.targetSets) : 0;
            binding.pbLiveSets.setProgress(Math.max(0, Math.min(100, pct)));
            binding.btnLiveContinue.setOnClickListener(v -> openSession(state.sessionId));
        } else if (state.mode == HomeViewModel.TrainingMode.DONE) {
            binding.tvTrainingBadge.setText("DONE");
            binding.tvTrainingBadge.setBackgroundResource(R.drawable.bg_badge_green);
            binding.tvTrainingBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_positive));

            binding.llTrainingDone.setVisibility(View.VISIBLE);
            binding.tvDoneSetsCount.setText(String.valueOf(state.completedSets));

            if (state.hasPreviousSameTemplate) {
                binding.llDoneDeltas.setVisibility(View.VISIBLE);
                applySetDeltaChip(state.setsDelta);
                applyVolumeDeltaChip(state.volumeDeltaKg, useLbs);
            } else {
                binding.llDoneDeltas.setVisibility(View.GONE);
            }

            String volStr = HomeViewModel.formatCompactVolume(state.totalVolumeKg, useLbs);
            binding.tvDoneSummary.setText(String.format(Locale.US, "%s • %dm • %d exercises",
                    volStr, state.durationMinutes, state.exerciseCount));

            binding.btnScheduleAgain.setVisibility(state.templateId != null ? View.VISIBLE : View.GONE);
            binding.btnScheduleAgain.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (state.templateId != null) {
                    args.putString("templateId", state.templateId);
                }
                Navigation.findNavController(requireView()).navigate(R.id.scheduleCalendarFragment, args);
            });
        } else if (state.mode == HomeViewModel.TrainingMode.SCHEDULED && state.templateId != null) {
            binding.tvTrainingBadge.setText("SCHEDULED");
            binding.tvTrainingBadge.setBackgroundResource(R.drawable.bg_badge_red);
            binding.tvTrainingBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.red_soft_text));

            binding.llTrainingIdle.setVisibility(View.VISIBLE);
            binding.tvIdleSubtitle.setText(String.format(Locale.US, "%d exercises • %d sets planned",
                    state.exerciseCount, state.targetSets));
            binding.btnStartTraining.setText("Start Workout");
            binding.btnStartTraining.setOnClickListener(v ->
                    viewModel.startTemplateSession(state.templateId, state.title, this::openSessionAsync));
        } else {
            binding.tvTrainingBadge.setText("REST DAY");
            binding.tvTrainingBadge.setBackgroundResource(R.drawable.bg_chip_neutral);
            binding.tvTrainingBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted));

            binding.llTrainingIdle.setVisibility(View.VISIBLE);
            binding.tvIdleSubtitle.setText("Start a freestyle session or open your workout library.");
            binding.btnStartTraining.setText("Start Freestyle");
            binding.btnStartTraining.setOnClickListener(v ->
                    viewModel.startFreestyleSession(this::openSessionAsync));
        }
    }

    private void applySetDeltaChip(int setsDelta) {
        if (setsDelta > 0) {
            binding.tvDeltaSets.setText(String.format(Locale.US, "+%d sets", setsDelta));
            binding.tvDeltaSets.setBackgroundResource(R.drawable.bg_badge_green);
            binding.tvDeltaSets.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_positive));
        } else if (setsDelta < 0) {
            binding.tvDeltaSets.setText(String.format(Locale.US, "%d sets", setsDelta));
            binding.tvDeltaSets.setBackgroundResource(R.drawable.bg_badge_red);
            binding.tvDeltaSets.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_negative));
        } else {
            binding.tvDeltaSets.setText("±0 sets");
            binding.tvDeltaSets.setBackgroundResource(R.drawable.bg_chip_neutral);
            binding.tvDeltaSets.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_neutral));
        }
    }

    private void applyVolumeDeltaChip(double deltaKg, boolean useLbs) {
        double disp = UnitPreferences.toDisplayWeight(deltaKg, useLbs);
        String unit = UnitPreferences.weightUnitLabel(useLbs);
        double absVal = Math.abs(disp);
        if (absVal < 0.05) {
            binding.tvDeltaVolume.setText(String.format(Locale.US, "±0 %s", unit));
            binding.tvDeltaVolume.setBackgroundResource(R.drawable.bg_chip_neutral);
            binding.tvDeltaVolume.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_neutral));
        } else if (disp > 0) {
            binding.tvDeltaVolume.setText(String.format(Locale.US, "↗ %.0f %s", absVal, unit));
            binding.tvDeltaVolume.setBackgroundResource(R.drawable.bg_badge_green);
            binding.tvDeltaVolume.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_positive));
        } else {
            binding.tvDeltaVolume.setText(String.format(Locale.US, "↘ %.0f %s", absVal, unit));
            binding.tvDeltaVolume.setBackgroundResource(R.drawable.bg_badge_red);
            binding.tvDeltaVolume.setTextColor(ContextCompat.getColor(requireContext(), R.color.progress_negative));
        }
    }

    private void renderDashboardCards() {
        HomeMetricsPreferences prefs = viewModel.getMetricsPrefs();
        String dayKey = HomeMetricsPreferences.dateKey(selectedDayMs);
        NumberFormat intFmt = NumberFormat.getIntegerInstance(Locale.US);

        // Steps + Goals
        int steps = prefs.getSteps(dayKey);
        int stepTarget = prefs.getStepTarget();
        int stepPct = stepTarget > 0 ? (int) Math.round(100.0 * steps / stepTarget) : 0;
        boolean hitSteps = steps >= stepTarget;

        binding.tvStepsCount.setText(intFmt.format(steps));
        binding.tvStepsPct.setText(String.format(Locale.US, "%d%%", stepPct));
        binding.pbSteps.setProgress(Math.min(100, stepPct));
        int stepColor = ContextCompat.getColor(requireContext(),
                hitSteps ? R.color.progress_positive : R.color.amber_badge_text);
        binding.pbSteps.setProgressTintList(ColorStateList.valueOf(stepColor));
        binding.tvStepsBadge.setText(hitSteps ? "HIT" : "BEHIND");
        binding.tvStepsBadge.setBackgroundResource(hitSteps ? R.drawable.bg_badge_green : R.drawable.bg_badge_amber);
        binding.tvStepsBadge.setTextColor(stepColor);

        binding.tvGoalsBadge.setVisibility(hitSteps ? View.VISIBLE : View.GONE);
        binding.tvGoalsSteps.setText(intFmt.format(steps));
        boolean viewingToday = HomeViewModel.isSameLocalDay(selectedDayMs, System.currentTimeMillis());
        binding.tvGoalsDateSub.setText(viewingToday
                ? "Today"
                : new SimpleDateFormat("MMM d", Locale.US).format(new Date(selectedDayMs)));
        binding.pbGoals.setProgress(Math.min(100, stepPct));
        binding.pbGoals.setProgressTintList(ColorStateList.valueOf(stepColor));
        binding.tvGoalStepTarget.setText(String.format(Locale.US, "%s/day", intFmt.format(stepTarget)));

        // Cardio
        int cardioDay = prefs.getCardioMinutes(dayKey);
        int cardioWeek = prefs.getRolling7DayCardioMinutes(selectedDayMs);
        binding.tvCardioMinutes.setText(String.valueOf(cardioDay));
        binding.tvCardioWeek.setText(String.format(Locale.US, "%d min this week", cardioWeek));
    }

    private void showStepsDialog() {
        HomeMetricsPreferences prefs = viewModel.getMetricsPrefs();
        String dayKey = HomeMetricsPreferences.dateKey(selectedDayMs);
        LinearLayout layout = dialogContainer(getResources().getDisplayMetrics().density);
        EditText etSteps = numberInput("Steps", String.valueOf(prefs.getSteps(dayKey)));
        layout.addView(etSteps);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Update Steps")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setSteps(dayKey, parseIntOrZero(etSteps.getText().toString(), 0));
                    renderDashboardCards();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showGoalsDialog() {
        HomeMetricsPreferences prefs = viewModel.getMetricsPrefs();
        LinearLayout layout = dialogContainer(getResources().getDisplayMetrics().density);
        EditText etTarget = numberInput("Daily steps goal", String.valueOf(prefs.getStepTarget()));
        layout.addView(etTarget);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Daily Goals")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setStepTarget(parseIntOrZero(etTarget.getText().toString(), 10000));
                    renderDashboardCards();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCardioDialog() {
        HomeMetricsPreferences prefs = viewModel.getMetricsPrefs();
        String dayKey = HomeMetricsPreferences.dateKey(selectedDayMs);
        LinearLayout layout = dialogContainer(getResources().getDisplayMetrics().density);
        EditText etMins = numberInput("Cardio minutes for day", String.valueOf(prefs.getCardioMinutes(dayKey)));
        layout.addView(etMins);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Log Cardio Minutes")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setCardioMinutes(dayKey, parseIntOrZero(etMins.getText().toString(), 0));
                    renderDashboardCards();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @NonNull
    private LinearLayout dialogContainer(float density) {
        int pad = (int) (18 * density);
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);
        return layout;
    }

    @NonNull
    private EditText numberInput(@NonNull String hint, @NonNull String initial) {
        EditText et = new EditText(requireContext());
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setHint(hint);
        et.setText(initial);
        return et;
    }

    private static int parseIntOrZero(@NonNull String raw, int fallback) {
        try {
            String trimmed = raw.trim();
            return trimmed.isEmpty() ? fallback : Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void openSessionAsync(@NonNull String sessionId) {
        if (isAdded()) {
            requireActivity().runOnUiThread(() -> openSession(sessionId));
        }
    }

    private void openSession(@NonNull String sessionId) {
        if (!isAdded() || getView() == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString("sessionId", sessionId);
        Navigation.findNavController(requireView()).navigate(R.id.activeWorkoutFragment, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
