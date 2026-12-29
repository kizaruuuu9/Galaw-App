package com.example.galaw.ui.workouts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.databinding.ItemWorkoutCardBinding;
import com.example.galaw.databinding.ItemWorkoutFolderBinding;
import java.util.ArrayList;
import java.util.List;

public class WorkoutsListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onToggleFolder(@NonNull WorkoutFolderEntity folder);
        void onFolderMore(@NonNull View anchor, @NonNull WorkoutFolderEntity folder);
        void onOpenWorkout(@NonNull WorkoutTemplateSummary summary);
        void onStartWorkout(@NonNull WorkoutTemplateSummary summary);
        void onWorkoutMore(@NonNull View anchor, @NonNull WorkoutTemplateSummary summary);
    }

    private final Listener listener;
    private final List<WorkoutsViewModel.ListRow> items = new ArrayList<>();

    public WorkoutsListAdapter(@NonNull Listener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<WorkoutsViewModel.ListRow> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == WorkoutsViewModel.ListRow.TYPE_FOLDER) {
            return new FolderViewHolder(ItemWorkoutFolderBinding.inflate(inflater, parent, false));
        }
        return new WorkoutViewHolder(ItemWorkoutCardBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        WorkoutsViewModel.ListRow row = items.get(position);
        if (holder instanceof FolderViewHolder && row instanceof WorkoutsViewModel.FolderRow) {
            ((FolderViewHolder) holder).bind((WorkoutsViewModel.FolderRow) row);
        } else if (holder instanceof WorkoutViewHolder && row instanceof WorkoutsViewModel.WorkoutRow) {
            ((WorkoutViewHolder) holder).bind(((WorkoutsViewModel.WorkoutRow) row).summary);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class FolderViewHolder extends RecyclerView.ViewHolder {
        private final ItemWorkoutFolderBinding binding;

        FolderViewHolder(ItemWorkoutFolderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(WorkoutsViewModel.FolderRow row) {
            WorkoutFolderEntity folder = row.folder;
            binding.tvFolderName.setText(folder.name);
            binding.tvFolderCount.setText("(" + row.workoutCount + ")");
            binding.ivChevron.setImageResource(
                    folder.isExpanded == 1 ? R.drawable.ic_chevron_down : R.drawable.ic_chevron_right
            );
            binding.getRoot().setOnClickListener(v -> listener.onToggleFolder(folder));
            binding.btnFolderMore.setOnClickListener(v -> listener.onFolderMore(v, folder));
        }
    }

    class WorkoutViewHolder extends RecyclerView.ViewHolder {
        private final ItemWorkoutCardBinding binding;

        WorkoutViewHolder(ItemWorkoutCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(WorkoutTemplateSummary summary) {
            binding.tvWorkoutName.setText(summary.template.name);
            binding.tvEditedBadge.setVisibility(summary.template.isEdited == 1 ? View.VISIBLE : View.GONE);

            if (summary.template.splitTag != null && !summary.template.splitTag.trim().isEmpty()) {
                binding.tvSplitBadge.setVisibility(View.VISIBLE);
                binding.tvSplitBadge.setText(summary.template.splitTag);
            } else {
                binding.tvSplitBadge.setVisibility(View.GONE);
            }

            binding.tvExerciseCountChip.setText(summary.exerciseCount + " exercises");
            binding.tvSetsCountChip.setText("~" + summary.totalSets + " sets");

            binding.getRoot().setOnClickListener(v -> listener.onOpenWorkout(summary));
            binding.btnStartWorkout.setOnClickListener(v -> listener.onStartWorkout(summary));
            binding.btnWorkoutMore.setOnClickListener(v -> listener.onWorkoutMore(v, summary));
        }
    }
}
