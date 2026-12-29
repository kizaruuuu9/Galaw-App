package com.example.galaw.ui.exercises;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.databinding.FragmentExerciseDetailBinding;
import com.example.galaw.databinding.ItemRelatedExerciseBinding;
import com.example.galaw.databinding.ItemSetHistoryBinding;
import com.google.android.material.tabs.TabLayout;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ExerciseDetailFragment extends Fragment {

    private FragmentExerciseDetailBinding binding;
    private ExerciseDetailViewModel viewModel;
    private String exerciseId = "";
    private ExerciseEntity currentExercise;
    private RelatedAdapter relatedAdapter;
    private SetHistoryAdapter historyAdapter;
    private boolean relatedObserved = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentExerciseDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            exerciseId = getArguments().getString("exerciseId", "");
        }

        viewModel = new ViewModelProvider(this).get(ExerciseDetailViewModel.class);

        relatedAdapter = new RelatedAdapter(ex -> {
            Bundle args = new Bundle();
            args.putString("exerciseId", ex.id);
            Navigation.findNavController(requireView()).navigate(R.id.exerciseDetailFragment, args);
        });
        binding.rvRelatedExercises.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRelatedExercises.setAdapter(relatedAdapter);

        historyAdapter = new SetHistoryAdapter();
        binding.rvSetHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSetHistory.setAdapter(historyAdapter);

        binding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                boolean showOverview = tab.getPosition() == 0;
                binding.overviewContainer.setVisibility(showOverview ? View.VISIBLE : View.GONE);
                binding.historyContainer.setVisibility(showOverview ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        viewModel.observeExercise(exerciseId).observe(getViewLifecycleOwner(), exercise -> {
            currentExercise = exercise;
            if (exercise == null) {
                return;
            }
            binding.tvExerciseName.setText(exercise.name);
            binding.tvBadgeTag.setText(exercise.isCustom == 1 ? getString(R.string.badge_custom) : exercise.category);
            boolean isCustom = exercise.isCustom == 1;
            binding.btnEdit.setVisibility(isCustom ? View.VISIBLE : View.GONE);
            binding.btnMore.setVisibility(isCustom ? View.VISIBLE : View.GONE);
            String desc = (exercise.instructions != null && !exercise.instructions.isEmpty())
                    ? exercise.instructions
                    : exercise.name + " targets " + exercise.category + ".";
            binding.tvDescription.setText(desc);

            List<String> metaParts = new ArrayList<>();
            if (exercise.exerciseType != null && !exercise.exerciseType.isEmpty()) {
                metaParts.add("Type: " + exercise.exerciseType);
            }
            if (exercise.equipment != null && !exercise.equipment.isEmpty()) {
                metaParts.add("Equipment: " + exercise.equipment);
            }
            if (exercise.profile != null && !exercise.profile.isEmpty()) {
                metaParts.add("Profile: " + exercise.profile);
            }
            if (exercise.position != null && !exercise.position.isEmpty()) {
                metaParts.add("Position: " + exercise.position);
            }
            if (exercise.isUnilateral == 1) {
                metaParts.add("Unilateral");
            }
            if (exercise.isAlternating == 1) {
                metaParts.add("Alternating");
            }
            if (exercise.trackBodyweight == 1) {
                metaParts.add("Track Bodyweight");
            }
            if (metaParts.isEmpty()) {
                binding.tvMetadataSummary.setVisibility(View.GONE);
            } else {
                binding.tvMetadataSummary.setVisibility(View.VISIBLE);
                binding.tvMetadataSummary.setText(String.join(" • ", metaParts));
            }

            binding.muscleMapView.setMuscles(exercise.primaryMuscles, exercise.secondaryMuscles);

            if (!relatedObserved) {
                relatedObserved = true;
                viewModel.observeRelated(exercise.category, exercise.id).observe(getViewLifecycleOwner(), related -> {
                    List<ExerciseEntity> list = related != null ? related : Collections.emptyList();
                    binding.tvRelatedCount.setText(String.valueOf(list.size()));
                    relatedAdapter.submit(list);
                });
            }
        });

        viewModel.observeSetHistory(exerciseId).observe(getViewLifecycleOwner(), sets -> {
            List<LoggedSetEntity> list = sets != null ? sets : Collections.emptyList();
            historyAdapter.submit(list);
            binding.tvEmptyHistory.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });

        com.example.galaw.ui.common.UnitPreferences.observeIsLbs(requireContext())
                .observe(getViewLifecycleOwner(), useLbs -> historyAdapter.notifyDataSetChanged());

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnEdit.setOnClickListener(v -> {
            if (currentExercise != null && currentExercise.isCustom == 1) {
                Bundle args = new Bundle();
                args.putString("exerciseId", currentExercise.id);
                Navigation.findNavController(v).navigate(R.id.createExerciseFragment, args);
            }
        });
        binding.btnMore.setOnClickListener(v -> {
            if (currentExercise == null || currentExercise.isCustom == 0) {
                return;
            }
            PopupMenu menu = new PopupMenu(requireContext(), v);
            menu.getMenu().add(0, 1, 0, "Edit Custom Exercise");
            menu.getMenu().add(0, 2, 1, "Delete Custom Exercise");
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    Bundle args = new Bundle();
                    args.putString("exerciseId", currentExercise.id);
                    Navigation.findNavController(requireView()).navigate(R.id.createExerciseFragment, args);
                    return true;
                } else if (item.getItemId() == 2) {
                    viewModel.deleteCustomExercise(currentExercise.id);
                    Navigation.findNavController(requireView()).navigateUp();
                    return true;
                }
                return false;
            });
            menu.show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnRelatedClick {
        void onClick(@NonNull ExerciseEntity exercise);
    }

    private static class RelatedAdapter extends RecyclerView.Adapter<RelatedAdapter.VH> {
        private final OnRelatedClick listener;
        private final List<ExerciseEntity> items = new ArrayList<>();

        RelatedAdapter(OnRelatedClick listener) {
            this.listener = listener;
        }

        void submit(List<ExerciseEntity> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemRelatedExerciseBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false
            ));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ExerciseEntity ex = items.get(position);
            holder.binding.tvRelatedName.setText(ex.name);
            String sub = ex.equipment != null && !ex.equipment.isEmpty()
                    ? ex.category + " • " + ex.equipment
                    : ex.category;
            holder.binding.tvRelatedSubtitle.setText(sub);
            holder.binding.getRoot().setOnClickListener(v -> listener.onClick(ex));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemRelatedExerciseBinding binding;

            VH(ItemRelatedExerciseBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }

    private static class SetHistoryAdapter extends RecyclerView.Adapter<SetHistoryAdapter.VH> {
        private final List<LoggedSetEntity> items = new ArrayList<>();
        private final DateFormat dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM);

        void submit(List<LoggedSetEntity> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemSetHistoryBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false
            ));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            LoggedSetEntity set = items.get(position);
            boolean useLbs = com.example.galaw.ui.common.UnitPreferences.isLbs(
                    holder.binding.getRoot().getContext()
            );
            String weightLabel = com.example.galaw.ui.common.UnitPreferences.formatWeight(
                    set.weightKg, useLbs
            );
            String sidePrefix = (set.side != null && !set.side.isEmpty()) ? (set.side + " • ") : "";
            holder.binding.tvHistoryWeightReps.setText(
                    String.format(Locale.US, "%s%s × %d reps", sidePrefix, weightLabel, set.reps)
            );
            long ts = set.completedAtMs != null ? set.completedAtMs : set.createdAtMs;
            holder.binding.tvHistoryDate.setText(dateFormat.format(new Date(ts)));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemSetHistoryBinding binding;

            VH(ItemSetHistoryBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
