package com.example.galaw.ui.workouts;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.databinding.ItemTemplateExerciseBinding;
import com.example.galaw.ui.common.FormatUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TemplateExerciseAdapter extends RecyclerView.Adapter<TemplateExerciseAdapter.ExerciseViewHolder> {

    public interface Listener {
        void onExerciseClick(@NonNull TemplateExerciseWithDetail item);
        void onMetadataChipsClick(@NonNull TemplateExerciseWithDetail item);
        void onExerciseMoreClick(@NonNull View anchor, @NonNull TemplateExerciseWithDetail item, boolean canGroupWithNext, boolean isGroupedWithNext);
        void onStartDrag(@NonNull RecyclerView.ViewHolder holder);
    }

    private final Listener listener;
    private final List<TemplateExerciseWithDetail> items = new ArrayList<>();

    public TemplateExerciseAdapter(@NonNull Listener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<TemplateExerciseWithDetail> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void onItemMove(int fromPosition, int toPosition) {
        if (fromPosition < 0 || toPosition < 0 || fromPosition >= items.size() || toPosition >= items.size()) {
            return;
        }
        Collections.swap(items, fromPosition, toPosition);
        notifyItemMoved(fromPosition, toPosition);
    }

    @NonNull
    public List<String> getOrderedIds() {
        List<String> ids = new ArrayList<>(items.size());
        for (TemplateExerciseWithDetail row : items) {
            ids.add(row.item.id);
        }
        return ids;
    }

    @NonNull
    @Override
    public ExerciseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTemplateExerciseBinding binding = ItemTemplateExerciseBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ExerciseViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ExerciseViewHolder holder, int position) {
        TemplateExerciseWithDetail row = items.get(position);
        boolean hasNext = position < items.size() - 1;
        boolean groupedWithNext = hasNext
                && items.get(position + 1).item.supersetGroup == row.item.supersetGroup;
        holder.bind(row, hasNext, groupedWithNext);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ExerciseViewHolder extends RecyclerView.ViewHolder {
        private final ItemTemplateExerciseBinding binding;

        ExerciseViewHolder(ItemTemplateExerciseBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        @SuppressLint("ClickableViewAccessibility")
        void bind(TemplateExerciseWithDetail row, boolean hasNext, boolean groupedWithNext) {
            binding.tvSupersetCode.setText(
                    FormatUtils.formatSupersetCode(row.item.supersetGroup, row.item.supersetIndex)
            );
            binding.tvExerciseName.setText(row.exerciseName);
            binding.tvChipSets.setText("SETS " + row.item.targetSets);
            binding.tvChipReps.setText("REPS " + FormatUtils.formatRepRange(row.item.repMin, row.item.repMax));
            binding.tvChipRest.setText(FormatUtils.formatRestChip(row.item.restSeconds));

            binding.getRoot().setOnClickListener(v -> listener.onExerciseClick(row));
            binding.layoutChips.setOnClickListener(v -> listener.onMetadataChipsClick(row));
            binding.btnExerciseMore.setOnClickListener(
                    v -> listener.onExerciseMoreClick(v, row, hasNext, groupedWithNext)
            );
            binding.dragHandleBox.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    listener.onStartDrag(this);
                }
                return false;
            });
        }
    }
}
