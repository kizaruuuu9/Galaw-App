package com.example.galaw.ui.session;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.databinding.ItemActiveExerciseBinding;
import com.example.galaw.databinding.ItemActiveSetRowBinding;
import com.example.galaw.ui.common.UnitPreferences;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ActiveSessionAdapter extends RecyclerView.Adapter<ActiveSessionAdapter.GroupVH> {

    private static final long AUTO_SAVE_DEBOUNCE_MS = 600L;

    public interface Listener {
        void onAutoSaveSet(
                @NonNull ActiveWorkoutViewModel.ExerciseGroup group,
                @NonNull LoggedSetEntity set,
                double weightKg,
                int reps,
                @Nullable Integer rir,
                boolean completed,
                boolean shouldStartRestTimer
        );
        boolean hasTriggeredRestTimer(@NonNull String setId);
        void markRestTimerTriggered(@NonNull String setId);
        void onAddSet(@NonNull ActiveWorkoutViewModel.ExerciseGroup group);
        void onStartRest(@NonNull ActiveWorkoutViewModel.ExerciseGroup group);
    }

    private final Listener listener;
    private final List<ActiveWorkoutViewModel.ExerciseGroup> groups = new ArrayList<>();
    private final Map<String, LoggedSetEntity> previousSetsByKey = new HashMap<>();
    private final Map<String, String> targetRepHintsByExerciseId = new HashMap<>();
    private final Handler saveHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Runnable> pendingCommits = new HashMap<>();
    @Nullable
    private RecyclerView attachedRecyclerView;
    private boolean useLbs = false;
    private boolean forceNextRefresh = false;

    public ActiveSessionAdapter(@NonNull Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return groups.get(position).exerciseId.hashCode();
    }

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        this.attachedRecyclerView = recyclerView;
    }

    @Override
    public void onDetachedFromRecyclerView(@NonNull RecyclerView recyclerView) {
        this.attachedRecyclerView = null;
        super.onDetachedFromRecyclerView(recyclerView);
    }

    public void setUseLbs(boolean useLbs) {
        if (this.useLbs != useLbs) {
            this.useLbs = useLbs;
            notifyIfNotFocused();
        }
    }

    public void setPreviousSets(@Nullable Map<String, LoggedSetEntity> prevMap) {
        Map<String, LoggedSetEntity> next = prevMap != null ? prevMap : new HashMap<>();
        if (samePreviousMap(previousSetsByKey, next)) {
            return;
        }
        previousSetsByKey.clear();
        previousSetsByKey.putAll(next);
        notifyIfNotFocused();
    }

    public void setTargetRepHints(@Nullable Map<String, String> hints) {
        Map<String, String> next = hints != null ? hints : new HashMap<>();
        if (targetRepHintsByExerciseId.equals(next)) {
            return;
        }
        targetRepHintsByExerciseId.clear();
        targetRepHintsByExerciseId.putAll(next);
        notifyIfNotFocused();
    }

    private void notifyIfNotFocused() {
        if (attachedRecyclerView != null && attachedRecyclerView.findFocus() instanceof EditText) {
            return;
        }
        notifyDataSetChanged();
    }

    private static boolean samePreviousMap(
            @NonNull Map<String, LoggedSetEntity> a,
            @NonNull Map<String, LoggedSetEntity> b
    ) {
        if (a.size() != b.size()) {
            return false;
        }
        for (Map.Entry<String, LoggedSetEntity> entry : a.entrySet()) {
            LoggedSetEntity vb = b.get(entry.getKey());
            LoggedSetEntity va = entry.getValue();
            if (vb == null || !Objects.equals(va.id, vb.id)
                    || Double.compare(va.weightKg, vb.weightKg) != 0
                    || va.reps != vb.reps
                    || !Objects.equals(va.rir, vb.rir)) {
                return false;
            }
        }
        return true;
    }

    public void forceNextRefresh() {
        forceNextRefresh = true;
    }

    public void flushPendingSaves() {
        List<Runnable> tasks = new ArrayList<>(pendingCommits.values());
        pendingCommits.clear();
        saveHandler.removeCallbacksAndMessages(null);
        for (Runnable r : tasks) {
            r.run();
        }
    }

    public void submitGroups(@NonNull List<ActiveWorkoutViewModel.ExerciseGroup> newGroups) {
        if (!forceNextRefresh && hasSameStructure(groups, newGroups)) {
            groups.clear();
            groups.addAll(newGroups);
            return;
        }
        forceNextRefresh = false;
        groups.clear();
        groups.addAll(newGroups);
        notifyDataSetChanged();
    }

    private static boolean hasSameStructure(
            @NonNull List<ActiveWorkoutViewModel.ExerciseGroup> current,
            @NonNull List<ActiveWorkoutViewModel.ExerciseGroup> incoming
    ) {
        if (current.isEmpty() || current.size() != incoming.size()) {
            return false;
        }
        for (int i = 0; i < current.size(); i++) {
            ActiveWorkoutViewModel.ExerciseGroup cg = current.get(i);
            ActiveWorkoutViewModel.ExerciseGroup ig = incoming.get(i);
            if (!cg.exerciseId.equals(ig.exerciseId) || cg.sets.size() != ig.sets.size()) {
                return false;
            }
            for (int j = 0; j < cg.sets.size(); j++) {
                if (!cg.sets.get(j).id.equals(ig.sets.get(j).id)) {
                    return false;
                }
            }
        }
        return true;
    }

    @NonNull
    @Override
    public GroupVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new GroupVH(ItemActiveExerciseBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        ));
    }

    @Override
    public void onBindViewHolder(@NonNull GroupVH holder, int position) {
        holder.bind(groups.get(position));
    }

    @Override
    public int getItemCount() {
        return groups.size();
    }

    class GroupVH extends RecyclerView.ViewHolder {
        private final ItemActiveExerciseBinding binding;

        GroupVH(ItemActiveExerciseBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ActiveWorkoutViewModel.ExerciseGroup group) {
            Context ctx = binding.getRoot().getContext();
            binding.tvExerciseName.setText(group.exerciseName);
            binding.tvWeightHeader.setText(UnitPreferences.weightUnitLabel(useLbs).toUpperCase(Locale.US));
            binding.btnStartRest.setText("Rest 2m");
            binding.btnStartRest.setOnClickListener(v -> listener.onStartRest(group));
            binding.btnAddSet.setOnClickListener(v -> {
                flushPendingSaves();
                listener.onAddSet(group);
            });

            binding.setsContainer.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(ctx);
            String targetRepRangeHint = targetRepHintsByExerciseId.get(group.exerciseId);

            for (LoggedSetEntity set : group.sets) {
                if (set.isCompleted == 1) {
                    listener.markRestTimerTriggered(set.id);
                }

                ItemActiveSetRowBinding row = ItemActiveSetRowBinding.inflate(
                        inflater, binding.setsContainer, false
                );
                LoggedSetEntity prevSet = previousSetsByKey.get(
                        ActiveWorkoutViewModel.setKey(group.exerciseId, set.setIndex, set.side)
                );
                if (prevSet == null && set.side == null) {
                    prevSet = previousSetsByKey.get(
                            ActiveWorkoutViewModel.setKey(group.exerciseId, set.setIndex)
                    );
                }
                boolean hasValidPrev = prevSet != null
                        && prevSet.isCompleted == 1
                        && prevSet.isDeleted == 0
                        && group.exerciseId.equals(prevSet.exerciseId);
                final LoggedSetEntity validPrevSet = hasValidPrev ? prevSet : null;

                String setLabel = (set.side != null && !set.side.isEmpty())
                        ? (set.setIndex + set.side)
                        : String.valueOf(set.setIndex);
                row.tvSetNumber.setText(setLabel);
                applyCompletedBadge(ctx, row, set.isCompleted == 1);

                if (validPrevSet != null) {
                    row.etWeight.setHint(ProgressDeltaCalculator.formatWeightHint(validPrevSet.weightKg, useLbs));
                    row.etReps.setHint(validPrevSet.reps > 0 ? String.valueOf(validPrevSet.reps) : "Reps");
                    row.etRir.setHint(validPrevSet.rir != null ? String.valueOf(validPrevSet.rir) : "RIR");
                    row.tvPreviousReference.setVisibility(View.VISIBLE);
                    String baseRef = ProgressDeltaCalculator.formatPreviousReference(
                            validPrevSet.weightKg, validPrevSet.reps, validPrevSet.rir, useLbs
                    );
                    if (set.side != null && !set.side.isEmpty()) {
                        baseRef = baseRef.replaceFirst("^Last:", "Last (" + set.side + "):");
                    }
                    row.tvPreviousReference.setText(baseRef);
                } else {
                    row.etWeight.setHint(UnitPreferences.weightUnitLabel(useLbs));
                    row.etReps.setHint(targetRepRangeHint != null && !targetRepRangeHint.isEmpty()
                            ? targetRepRangeHint
                            : "Reps");
                    row.etRir.setHint("RIR");
                    row.tvPreviousReference.setVisibility(View.GONE);
                    row.tvPreviousReference.setText("");
                }

                if (set.weightKg > 0.0) {
                    double displayW = Math.round(UnitPreferences.toDisplayWeight(set.weightKg, useLbs) * 10.0) / 10.0;
                    setTextPreservingCursor(row.etWeight, formatDisplayWeight(displayW));
                } else {
                    setTextPreservingCursor(row.etWeight, "");
                }
                setTextPreservingCursor(row.etReps, set.reps > 0 ? String.valueOf(set.reps) : "");
                setTextPreservingCursor(row.etRir, set.rir != null ? String.valueOf(set.rir) : "");

                updateRowDeltas(ctx, row, validPrevSet, useLbs);

                final Runnable commitTask = () -> {
                    pendingCommits.remove(set.id);
                    Double rawWeight = parseDoubleOrNull(row.etWeight.getText().toString());
                    Integer parsedReps = parseIntegerOrNull(row.etReps.getText().toString());
                    Integer parsedRir = parseIntegerOrNull(row.etRir.getText().toString());

                    boolean validComplete = ProgressDeltaCalculator.isValidWeightAndReps(rawWeight, parsedReps);
                    double kg = rawWeight != null ? UnitPreferences.toCanonicalKg(rawWeight, useLbs) : 0.0;
                    int repsVal = parsedReps != null ? parsedReps : 0;

                    boolean shouldStartTimer = false;
                    if (validComplete && !listener.hasTriggeredRestTimer(set.id)) {
                        listener.markRestTimerTriggered(set.id);
                        shouldStartTimer = true;
                    }

                    applyCompletedBadge(ctx, row, validComplete);
                    listener.onAutoSaveSet(group, set, kg, repsVal, parsedRir, validComplete, shouldStartTimer);
                };

                TextWatcher watcher = new SimpleWatcher(() -> {
                    updateRowDeltas(ctx, row, validPrevSet, useLbs);
                    Runnable prev = pendingCommits.get(set.id);
                    if (prev != null) {
                        saveHandler.removeCallbacks(prev);
                    }
                    pendingCommits.put(set.id, commitTask);
                    saveHandler.postDelayed(commitTask, AUTO_SAVE_DEBOUNCE_MS);
                });

                View.OnFocusChangeListener focusFlush = (v, hasFocus) -> {
                    if (!hasFocus && pendingCommits.containsKey(set.id)) {
                        saveHandler.removeCallbacks(commitTask);
                        commitTask.run();
                    }
                };

                row.etWeight.addTextChangedListener(watcher);
                row.etReps.addTextChangedListener(watcher);
                row.etRir.addTextChangedListener(watcher);
                row.etWeight.setOnFocusChangeListener(focusFlush);
                row.etReps.setOnFocusChangeListener(focusFlush);
                row.etRir.setOnFocusChangeListener(focusFlush);

                binding.setsContainer.addView(row.getRoot());
            }
        }
    }

    private static void setTextPreservingCursor(@NonNull EditText et, @NonNull String value) {
        if (et.hasFocus()) {
            return;
        }
        String current = et.getText() != null ? et.getText().toString() : "";
        if (!current.equals(value)) {
            et.setText(value);
            if (!value.isEmpty()) {
                et.setSelection(value.length());
            }
        }
    }

    private static void applyCompletedBadge(
            @NonNull Context ctx,
            @NonNull ItemActiveSetRowBinding row,
            boolean completed
    ) {
        row.tvSetNumber.setBackgroundResource(
                completed ? R.drawable.bg_badge_green : R.drawable.bg_chip_neutral
        );
        row.tvSetNumber.setTextColor(ContextCompat.getColor(
                ctx, completed ? R.color.progress_positive : R.color.text_primary
        ));
    }

    @NonNull
    private static String formatDisplayWeight(double displayW) {
        if (Math.abs(displayW - Math.rint(displayW)) < 0.05) {
            return String.format(Locale.US, "%.0f", Math.rint(displayW));
        }
        return String.format(Locale.US, "%.1f", displayW);
    }

    private static void updateRowDeltas(
            @NonNull Context ctx,
            @NonNull ItemActiveSetRowBinding row,
            @Nullable LoggedSetEntity prevSet,
            boolean useLbs
    ) {
        if (prevSet == null) {
            row.tvDeltaWeight.setVisibility(View.GONE);
            row.tvDeltaReps.setVisibility(View.GONE);
            row.tvDeltaRir.setVisibility(View.GONE);
            return;
        }

        Double curWeight = parseDoubleOrNull(row.etWeight.getText().toString());
        applyDelta(
                ctx,
                row.tvDeltaWeight,
                ProgressDeltaCalculator.computeWeightDelta(curWeight, prevSet.weightKg, useLbs)
        );

        Integer curReps = parseIntegerOrNull(row.etReps.getText().toString());
        applyDelta(
                ctx,
                row.tvDeltaReps,
                ProgressDeltaCalculator.computeIntDelta(curReps, prevSet.reps > 0 ? prevSet.reps : null)
        );

        Integer curRir = parseIntegerOrNull(row.etRir.getText().toString());
        applyDelta(
                ctx,
                row.tvDeltaRir,
                ProgressDeltaCalculator.computeIntDelta(curRir, prevSet.rir)
        );
    }

    private static void applyDelta(
            @NonNull Context ctx,
            @NonNull TextView view,
            @Nullable ProgressDeltaCalculator.DeltaResult result
    ) {
        if (result == null) {
            view.setVisibility(View.GONE);
            return;
        }
        view.setVisibility(View.VISIBLE);
        view.setText(result.label);
        int colorRes;
        switch (result.sentiment) {
            case POSITIVE:
                colorRes = R.color.progress_positive;
                break;
            case NEGATIVE:
                colorRes = R.color.progress_negative;
                break;
            case NEUTRAL:
            default:
                colorRes = R.color.progress_neutral;
                break;
        }
        view.setTextColor(ContextCompat.getColor(ctx, colorRes));
    }

    @Nullable
    private static Double parseDoubleOrNull(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    private static Integer parseIntegerOrNull(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static class SimpleWatcher implements TextWatcher {
        private final Runnable onChanged;

        SimpleWatcher(Runnable onChanged) {
            this.onChanged = onChanged;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {}

        @Override
        public void afterTextChanged(Editable s) {
            onChanged.run();
        }
    }
}
