package com.example.galaw.ui.workouts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.databinding.BottomSheetWorkoutBreakdownBinding;
import com.example.galaw.databinding.ItemMuscleBreakdownBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.ArrayList;
import java.util.List;

public class WorkoutBreakdownBottomSheet extends BottomSheetDialogFragment {

    private BottomSheetWorkoutBreakdownBinding binding;
    private List<WorkoutDetailViewModel.MuscleBreakdownItem> items = new ArrayList<>();

    public void setBreakdownItems(@NonNull List<WorkoutDetailViewModel.MuscleBreakdownItem> breakdown) {
        this.items = new ArrayList<>(breakdown);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetWorkoutBreakdownBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        int maxSets = 1;
        for (WorkoutDetailViewModel.MuscleBreakdownItem item : items) {
            if (item.workingSets > maxSets) {
                maxSets = item.workingSets;
            }
        }
        binding.tvBreakdownSubtitle.setText("Working Sets by Muscle Group");
        binding.rvMuscleBreakdown.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMuscleBreakdown.setAdapter(new BreakdownAdapter(items, maxSets));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class BreakdownAdapter extends RecyclerView.Adapter<BreakdownAdapter.VH> {
        private final List<WorkoutDetailViewModel.MuscleBreakdownItem> items;
        private final int maxSets;

        BreakdownAdapter(List<WorkoutDetailViewModel.MuscleBreakdownItem> items, int maxSets) {
            this.items = items;
            this.maxSets = Math.max(1, maxSets);
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemMuscleBreakdownBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false
            ));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            WorkoutDetailViewModel.MuscleBreakdownItem item = items.get(position);
            holder.binding.tvMuscleName.setText(item.muscleName);
            holder.binding.tvMuscleSets.setText(item.workingSets + (item.workingSets == 1 ? " set" : " sets"));
            holder.binding.progressMuscleSets.setProgress((int) ((item.workingSets * 100f) / maxSets));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemMuscleBreakdownBinding binding;

            VH(ItemMuscleBreakdownBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
