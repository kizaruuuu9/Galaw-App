package com.example.galaw.ui.library;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.galaw.R;
import com.example.galaw.databinding.FragmentLibraryBinding;
import com.example.galaw.ui.exercises.ExercisePickerAdapter;
import com.example.galaw.ui.exercises.ExercisePickerViewModel;
import java.util.Collections;
import java.util.List;

public class LibraryFragment extends Fragment {

    private FragmentLibraryBinding binding;
    private ExercisePickerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLibraryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.btnMenu.setOnClickListener(v -> com.example.galaw.ui.common.DrawerHost.open(this));
        viewModel = new ViewModelProvider(this).get(ExercisePickerViewModel.class);

        ExercisePickerAdapter adapter = new ExercisePickerAdapter(false, exercise -> {
            Bundle args = new Bundle();
            args.putString("exerciseId", exercise.id);
            Navigation.findNavController(requireView()).navigate(R.id.exerciseDetailFragment, args);
        });
        adapter.setEditCustomListener(exercise -> {
            Bundle args = new Bundle();
            args.putString("exerciseId", exercise.id);
            Navigation.findNavController(requireView()).navigate(R.id.createExerciseFragment, args);
        });
        binding.rvLibraryExercises.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvLibraryExercises.setAdapter(adapter);

        viewModel.getFilteredExercises().observe(getViewLifecycleOwner(), list -> {
            List<com.example.galaw.data.local.entity.ExerciseEntity> items =
                    list != null ? list : Collections.emptyList();
            adapter.submitList(items);
            binding.tvEmptyLibrary.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            binding.tvEmptyLibrary.setText(viewModel.isCustomOnlyFilter()
                    ? "No custom exercises yet"
                    : "No matching exercises found");
        });

        binding.etSearchLibrary.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.btnCustomFilter.setOnClickListener(v -> {
            boolean active = viewModel.toggleCustomOnlyFilter();
            updateCustomFilterButton(active);
        });
        updateCustomFilterButton(viewModel.isCustomOnlyFilter());

        binding.btnAddCustom.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.createExerciseFragment));
    }

    private void updateCustomFilterButton(boolean active) {
        if (binding == null) {
            return;
        }
        int bgColor = ContextCompat.getColor(requireContext(), active ? R.color.red_badge_bg : R.color.bg_obsidian);
        int strokeColor = ContextCompat.getColor(requireContext(), active ? R.color.red_primary : R.color.border_subtle);
        int textColor = ContextCompat.getColor(requireContext(), active ? R.color.red_soft_text : R.color.text_primary);
        binding.btnCustomFilter.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        binding.btnCustomFilter.setStrokeColor(ColorStateList.valueOf(strokeColor));
        binding.btnCustomFilter.setTextColor(textColor);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
