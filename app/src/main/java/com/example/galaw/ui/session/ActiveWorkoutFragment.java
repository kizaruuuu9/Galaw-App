package com.example.galaw.ui.session;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.databinding.FragmentActiveWorkoutBinding;
import com.example.galaw.databinding.PopupSessionActionsBinding;
import com.example.galaw.timer.RestTimerCalculator;
import com.example.galaw.timer.RestTimerService;
import com.example.galaw.ui.common.UnitPreferences;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ActiveWorkoutFragment extends Fragment implements ActiveSessionAdapter.Listener {

    public static final String RESULT_SESSION_EXERCISE_KEY = "session_add_exercise_result";
    public static final String EXTRA_EXERCISE_ID = "exercise_id";
    public static final String EXTRA_EXERCISE_IDS = "exercise_ids";

    private FragmentActiveWorkoutBinding binding;
    private ActiveWorkoutViewModel viewModel;
    private ActiveSessionAdapter adapter;
    private String sessionId = "";
    private WorkoutSessionEntity currentSession;
    private WorkoutTemplateEntity currentTemplate;
    private String observedTemplateId;
    private List<ActiveWorkoutViewModel.ExerciseGroup> currentGroups = Collections.emptyList();
    private boolean exerciseBarVisible = true;
    private RestTimerStateEntity currentTimer;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> notificationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {});

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (binding == null) {
                return;
            }
            updateElapsedDisplay();
            long now = System.currentTimeMillis();
            if (currentTimer != null) {
                RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(currentTimer, now);
                binding.restTimerBanner.setVisibility(View.VISIBLE);
                String name = currentTimer.exerciseName != null ? currentTimer.exerciseName : "Rest";
                binding.tvTimerLabel.setText(snap.isCompleted ? "Rest Complete • " + name : "Rest • " + name);
                binding.tvTimerCountdown.setText(RestTimerCalculator.formatCountdown(snap.remainingMs));
                binding.btnTimerPauseResume.setText(snap.isPaused ? "Resume" : "Pause");
            } else {
                binding.restTimerBanner.setVisibility(View.GONE);
            }
            uiHandler.postDelayed(this, 500L);
        }
    };

    private void updateElapsedDisplay() {
        if (binding == null || currentSession == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long elapsedMs = viewModel.getEffectiveElapsedMs(sessionId, currentSession.startedAtMs, now);
        String clock = ActiveWorkoutViewModel.formatElapsedClock(elapsedMs);
        boolean paused = viewModel.isSessionPaused(sessionId);
        binding.tvSessionElapsed.setText(paused ? clock + " • Paused" : clock);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentActiveWorkoutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            sessionId = getArguments().getString("sessionId", "");
        }
        requestNotificationPermissionIfNeeded();

        viewModel = new ViewModelProvider(this).get(ActiveWorkoutViewModel.class);
        adapter = new ActiveSessionAdapter(this);
        adapter.setUseLbs(UnitPreferences.isLbs(requireContext()));
        UnitPreferences.observeIsLbs(requireContext()).observe(getViewLifecycleOwner(), useLbs -> {
            if (adapter != null && useLbs != null) {
                adapter.setUseLbs(useLbs);
            }
        });
        binding.rvActiveExercises.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvActiveExercises.setItemAnimator(null);
        binding.rvActiveExercises.setAdapter(adapter);

        getParentFragmentManager().setFragmentResultListener(
                RESULT_SESSION_EXERCISE_KEY,
                getViewLifecycleOwner(),
                (key, bundle) -> {
                    if (sessionId.isEmpty()) {
                        return;
                    }
                    ArrayList<String> ids = bundle.getStringArrayList(EXTRA_EXERCISE_IDS);
                    if (ids != null && !ids.isEmpty()) {
                        for (String id : ids) {
                            viewModel.addSet(sessionId, id);
                        }
                    } else {
                        String exerciseId = bundle.getString(EXTRA_EXERCISE_ID);
                        if (exerciseId != null) {
                            viewModel.addSet(sessionId, exerciseId);
                        }
                    }
                }
        );

        viewModel.observeSession(sessionId).observe(getViewLifecycleOwner(), session -> {
            currentSession = session;
            if (session != null) {
                binding.tvSessionTitle.setText(session.name);
                updateElapsedDisplay();
                if (session.templateId != null && !session.templateId.equals(observedTemplateId)) {
                    observedTemplateId = session.templateId;
                    viewModel.observeTemplate(observedTemplateId).observe(getViewLifecycleOwner(),
                            template -> currentTemplate = template);
                }
            }
        });

        viewModel.observeExerciseGroups(sessionId).observe(getViewLifecycleOwner(), groups -> {
            currentGroups = groups != null ? groups : Collections.emptyList();
            adapter.submitGroups(currentGroups);
            renderExerciseBar(currentGroups);
        });

        viewModel.observePreviousSetsMap(sessionId).observe(getViewLifecycleOwner(), prevMap ->
                adapter.setPreviousSets(prevMap));

        viewModel.observeTargetRepHints(sessionId).observe(getViewLifecycleOwner(), hints ->
                adapter.setTargetRepHints(hints));

        viewModel.observeTimerState().observe(getViewLifecycleOwner(), state -> currentTimer = state);

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnSessionMore.setOnClickListener(this::showSessionKebabMenu);

        binding.btnDiscardWorkout.setOnClickListener(v -> confirmDeleteSession());

        binding.btnAddSessionExercise.setOnClickListener(v -> openAddExercisePicker());

        binding.btnTimerMinus.setOnClickListener(v -> sendTimerService(
                RestTimerService.adjustIntent(requireContext(), -15)
        ));
        binding.btnTimerPlus.setOnClickListener(v -> sendTimerService(
                RestTimerService.adjustIntent(requireContext(), 30)
        ));
        binding.btnTimerPauseResume.setOnClickListener(v -> {
            if (currentTimer != null) {
                RestTimerCalculator.TimerSnapshot snap =
                        RestTimerCalculator.compute(currentTimer, System.currentTimeMillis());
                String action = snap.isPaused ? RestTimerService.ACTION_RESUME : RestTimerService.ACTION_PAUSE;
                sendTimerService(RestTimerService.actionIntent(requireContext(), action));
            }
        });
        binding.btnTimerSkip.setOnClickListener(v -> sendTimerService(
                RestTimerService.actionIntent(requireContext(), RestTimerService.ACTION_STOP)
        ));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) {
            adapter.setUseLbs(UnitPreferences.isLbs(requireContext()));
        }
        uiHandler.removeCallbacks(ticker);
        ticker.run();
    }

    @Override
    public void onPause() {
        if (adapter != null) {
            adapter.flushPendingSaves();
        }
        uiHandler.removeCallbacks(ticker);
        super.onPause();
    }

    @Override
    public void onAutoSaveSet(
            @NonNull ActiveWorkoutViewModel.ExerciseGroup group,
            @NonNull LoggedSetEntity set,
            double weightKg,
            int reps,
            @Nullable Integer rir,
            boolean completed,
            boolean shouldStartRestTimer
    ) {
        viewModel.saveSet(set, weightKg, reps, rir, completed);
        if (shouldStartRestTimer) {
            startRestTimer(group.exerciseName, 120);
        }
    }

    @Override
    public boolean hasTriggeredRestTimer(@NonNull String setId) {
        return viewModel.hasTriggeredRestTimer(setId);
    }

    @Override
    public void markRestTimerTriggered(@NonNull String setId) {
        viewModel.markRestTimerTriggered(setId);
    }

    @Override
    public void onAddSet(@NonNull ActiveWorkoutViewModel.ExerciseGroup group) {
        viewModel.addSet(sessionId, group.exerciseId);
    }

    @Override
    public void onStartRest(@NonNull ActiveWorkoutViewModel.ExerciseGroup group) {
        startRestTimer(group.exerciseName, 120);
    }

    private void startRestTimer(@NonNull String exerciseName, int durationSec) {
        Intent intent = RestTimerService.startIntent(
                requireContext(),
                viewModel.getUserId(),
                sessionId,
                exerciseName,
                durationSec
        );
        sendTimerService(intent);
    }

    private void sendTimerService(@NonNull Intent intent) {
        ContextCompat.startForegroundService(requireContext(), intent);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    public void onDestroyView() {
        if (adapter != null) {
            adapter.flushPendingSaves();
        }
        uiHandler.removeCallbacks(ticker);
        super.onDestroyView();
        binding = null;
    }

    private void showSessionKebabMenu(@NonNull View anchor) {
        PopupSessionActionsBinding popupBinding = PopupSessionActionsBinding.inflate(
                LayoutInflater.from(requireContext())
        );
        popupBinding.tvPauseSessionLabel.setText(
                viewModel.isSessionPaused(sessionId) ? "Resume Session" : "Pause Session"
        );
        popupBinding.tvHideExerciseBarLabel.setText(
                exerciseBarVisible ? "Hide Exercise Bar" : "Show Exercise Bar"
        );

        PopupWindow popup = new PopupWindow(
                popupBinding.getRoot(),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(16f);

        popupBinding.actionAddExercises.setOnClickListener(v -> {
            popup.dismiss();
            openAddExercisePicker();
        });
        popupBinding.actionPauseSession.setOnClickListener(v -> {
            popup.dismiss();
            viewModel.toggleSessionPaused(sessionId);
            updateElapsedDisplay();
        });
        popupBinding.actionEndSession.setOnClickListener(v -> {
            popup.dismiss();
            confirmEndSession();
        });
        popupBinding.actionReorderExercises.setOnClickListener(v -> {
            popup.dismiss();
            showReorderExercisesDialog();
        });
        popupBinding.actionHideExerciseBar.setOnClickListener(v -> {
            popup.dismiss();
            exerciseBarVisible = !exerciseBarVisible;
            if (binding != null) {
                binding.exerciseBarScroll.setVisibility(
                        exerciseBarVisible && !currentGroups.isEmpty() ? View.VISIBLE : View.GONE
                );
            }
        });
        popupBinding.actionScheduleSession.setOnClickListener(v -> {
            popup.dismiss();
            showScheduleSessionDialog();
        });
        popupBinding.actionViewWorkout.setOnClickListener(v -> {
            popup.dismiss();
            if (currentSession != null && currentSession.templateId != null
                    && !currentSession.templateId.trim().isEmpty()) {
                Bundle args = new Bundle();
                args.putString("templateId", currentSession.templateId);
                Navigation.findNavController(requireView()).navigate(R.id.workoutDetailFragment, args);
            } else {
                Toast.makeText(requireContext(), "No saved workout template linked", Toast.LENGTH_SHORT).show();
            }
        });
        popupBinding.actionResetWorkout.setOnClickListener(v -> {
            popup.dismiss();
            confirmResetWorkout();
        });
        popupBinding.actionShareSession.setOnClickListener(v -> {
            popup.dismiss();
            shareSessionSummary();
        });
        popupBinding.actionDeleteSession.setOnClickListener(v -> {
            popup.dismiss();
            confirmDeleteSession();
        });

        popup.showAsDropDown(anchor, 0, 8);
    }

    private void openAddExercisePicker() {
        Bundle args = new Bundle();
        args.putString("mode", "session");
        Navigation.findNavController(requireView()).navigate(R.id.exercisePickerFragment, args);
    }

    private void confirmEndSession() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("End Session?")
                .setMessage("Save completed sets and finish this workout session?")
                .setPositiveButton("End Session", (d, w) -> {
                    if (adapter != null) {
                        adapter.flushPendingSaves();
                    }
                    RestTimerService.cancelNotificationAndStop(requireContext());
                    viewModel.finishSession(sessionId);
                    Navigation.findNavController(requireView()).navigateUp();
                })
                .setNegativeButton("Keep Lifting", null)
                .show();
    }

    private void confirmResetWorkout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reset Workout?")
                .setMessage("Uncheck all completed sets and reset the session elapsed timer?")
                .setPositiveButton("Reset", (d, w) -> {
                    if (adapter != null) {
                        adapter.forceNextRefresh();
                    }
                    RestTimerService.cancelNotificationAndStop(requireContext());
                    viewModel.resetWorkoutSets(sessionId);
                    Toast.makeText(requireContext(), "Workout reset", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteSession() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete Session?")
                .setMessage("All sets logged in this active session will be deleted.")
                .setPositiveButton("Delete", (d, w) -> {
                    RestTimerService.cancelNotificationAndStop(requireContext());
                    viewModel.discardSession(sessionId);
                    Navigation.findNavController(requireView()).navigateUp();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showReorderExercisesDialog() {
        if (currentGroups.size() < 2) {
            Toast.makeText(requireContext(), "Need at least 2 exercises to reorder", Toast.LENGTH_SHORT).show();
            return;
        }
        List<ActiveWorkoutViewModel.ExerciseGroup> working = new ArrayList<>(currentGroups);
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (16 * density);

        ScrollView scrollView = new ScrollView(requireContext());
        LinearLayout listLayout = new LinearLayout(requireContext());
        listLayout.setOrientation(LinearLayout.VERTICAL);
        listLayout.setPadding(pad, (int) (8 * density), pad, (int) (8 * density));
        scrollView.addView(listLayout);

        final Runnable[] renderRows = new Runnable[1];
        renderRows[0] = () -> {
            listLayout.removeAllViews();
            for (int i = 0; i < working.size(); i++) {
                final int index = i;
                ActiveWorkoutViewModel.ExerciseGroup g = working.get(i);
                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(0, (int) (6 * density), 0, (int) (6 * density));

                TextView label = new TextView(requireContext());
                label.setText(String.format(Locale.US, "%d. %s", i + 1, g.exerciseName));
                label.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
                label.setTextSize(14f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                row.addView(label, lp);

                TextView btnUp = new TextView(requireContext());
                btnUp.setText("↑");
                btnUp.setPadding((int) (12 * density), (int) (6 * density), (int) (12 * density), (int) (6 * density));
                btnUp.setTextSize(16f);
                btnUp.setTextColor(ContextCompat.getColor(requireContext(),
                        index > 0 ? R.color.text_primary : R.color.text_muted));
                btnUp.setEnabled(index > 0);
                btnUp.setOnClickListener(v -> {
                    Collections.swap(working, index, index - 1);
                    renderRows[0].run();
                });
                row.addView(btnUp);

                TextView btnDown = new TextView(requireContext());
                btnDown.setText("↓");
                btnDown.setPadding((int) (12 * density), (int) (6 * density), (int) (4 * density), (int) (6 * density));
                btnDown.setTextSize(16f);
                btnDown.setTextColor(ContextCompat.getColor(requireContext(),
                        index < working.size() - 1 ? R.color.text_primary : R.color.text_muted));
                btnDown.setEnabled(index < working.size() - 1);
                btnDown.setOnClickListener(v -> {
                    Collections.swap(working, index, index + 1);
                    renderRows[0].run();
                });
                row.addView(btnDown);

                listLayout.addView(row);
            }
        };
        renderRows[0].run();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reorder Exercises")
                .setView(scrollView)
                .setPositiveButton("Save", (d, w) -> {
                    List<String> orderedIds = new ArrayList<>();
                    for (ActiveWorkoutViewModel.ExerciseGroup g : working) {
                        orderedIds.add(g.exerciseId);
                    }
                    viewModel.reorderSessionExercises(sessionId, orderedIds);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showScheduleSessionDialog() {
        Bundle args = new Bundle();
        if (currentSession != null && currentSession.templateId != null
                && !currentSession.templateId.trim().isEmpty()) {
            args.putString("templateId", currentSession.templateId);
        }
        Navigation.findNavController(requireView()).navigate(R.id.scheduleCalendarFragment, args);
    }

    private void shareSessionSummary() {
        boolean useLbs = UnitPreferences.isLbs(requireContext());
        StringBuilder sb = new StringBuilder();
        String title = currentSession != null ? currentSession.name : "Galaw Workout";
        sb.append(title);
        if (binding != null) {
            sb.append(" (").append(binding.tvSessionElapsed.getText()).append(")");
        }
        sb.append("\n\n");
        for (ActiveWorkoutViewModel.ExerciseGroup group : currentGroups) {
            sb.append(group.exerciseName).append("\n");
            for (LoggedSetEntity set : group.sets) {
                if (set.isCompleted == 1) {
                    sb.append("  Set ").append(set.setIndex).append(": ")
                            .append(UnitPreferences.formatWeight(set.weightKg, useLbs))
                            .append(" x ").append(set.reps);
                    if (set.rir != null) {
                        sb.append(" @ RIR ").append(set.rir);
                    }
                    sb.append("\n");
                }
            }
        }
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_SUBJECT, title);
        sendIntent.putExtra(Intent.EXTRA_TEXT, sb.toString().trim());
        startActivity(Intent.createChooser(sendIntent, "Share Session"));
    }

    private void renderExerciseBar(@NonNull List<ActiveWorkoutViewModel.ExerciseGroup> groups) {
        if (binding == null) {
            return;
        }
        binding.exerciseBarChips.removeAllViews();
        boolean show = exerciseBarVisible && !groups.isEmpty();
        binding.exerciseBarScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        if (groups.isEmpty()) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (10 * density);
        int padV = (int) (6 * density);
        int gap = (int) (8 * density);
        for (int i = 0; i < groups.size(); i++) {
            final int pos = i;
            ActiveWorkoutViewModel.ExerciseGroup g = groups.get(i);
            TextView chip = new TextView(requireContext());
            chip.setBackgroundResource(R.drawable.bg_chip_neutral);
            chip.setPadding(padH, padV, padH, padV);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            chip.setTextSize(12f);
            chip.setText(String.format(Locale.US, "%dA %s", i + 1, abbreviateExercise(g.exerciseName)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < groups.size() - 1) {
                lp.setMarginEnd(gap);
            }
            chip.setOnClickListener(v -> {
                if (binding != null && binding.rvActiveExercises.getLayoutManager() instanceof LinearLayoutManager) {
                    ((LinearLayoutManager) binding.rvActiveExercises.getLayoutManager())
                            .scrollToPositionWithOffset(pos, 0);
                }
            });
            binding.exerciseBarChips.addView(chip, lp);
        }
    }

    @NonNull
    private static String abbreviateExercise(@Nullable String name) {
        if (name == null || name.trim().isEmpty()) {
            return "EX";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].length() > 6 ? parts[0].substring(0, 6).toUpperCase(Locale.US) : parts[0].toUpperCase(Locale.US);
        }
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty() && Character.isLetterOrDigit(p.charAt(0))) {
                sb.append(Character.toUpperCase(p.charAt(0)));
                if (sb.length() >= 3) {
                    break;
                }
            }
        }
        return sb.length() > 0 ? sb.toString() : "EX";
    }
}
