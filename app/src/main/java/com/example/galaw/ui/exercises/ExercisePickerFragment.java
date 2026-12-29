package com.example.galaw.ui.exercises;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.databinding.BottomSheetExerciseFilterBinding;
import com.example.galaw.databinding.DialogNewFolderBinding;
import com.example.galaw.databinding.DialogNewWorkoutBinding;
import com.example.galaw.databinding.FragmentExercisePickerBinding;
import com.example.galaw.ui.workouts.ExerciseMetadataFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ExercisePickerFragment extends Fragment {

    private FragmentExercisePickerBinding binding;
    private ExercisePickerViewModel viewModel;
    private String mode = "add";
    private String templateId = "";
    private String replaceTemplateExerciseId = "";
    private ExercisePickerAdapter adapter;
    private List<WorkoutFolderEntity> cachedFolders = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentExercisePickerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ArrayList<String> preselected = new ArrayList<>();
        if (getArguments() != null) {
            mode = getArguments().getString("mode", "add");
            templateId = getArguments().getString("templateId", "");
            replaceTemplateExerciseId = getArguments().getString("replaceTemplateExerciseId", "");
            ArrayList<String> passed = getArguments().getStringArrayList("selectedIds");
            if (passed != null) {
                preselected = passed;
            }
        }

        boolean isNewWorkout = "new_workout".equals(mode);
        boolean isAlternatives = "alternatives".equals(mode);
        boolean isReplace = "replace".equals(mode);
        boolean isSession = "session".equals(mode);
        boolean multiSelect = !isReplace;

        binding.tvPickerTitle.setText(resolveTitle(mode));
        binding.btnTopAction.setVisibility(View.VISIBLE);

        viewModel = new ViewModelProvider(this).get(ExercisePickerViewModel.class);
        viewModel.getFolders().observe(getViewLifecycleOwner(), folders ->
                cachedFolders = folders != null ? folders : new ArrayList<>());

        adapter = new ExercisePickerAdapter(multiSelect, exercise -> {
            if (isReplace && !replaceTemplateExerciseId.isEmpty()) {
                viewModel.replaceTemplateExercise(replaceTemplateExerciseId, exercise.id);
                Navigation.findNavController(requireView()).navigateUp();
            }
        });
        if (isAlternatives && !preselected.isEmpty()) {
            adapter.setSelectedIds(preselected);
        }
        adapter.setSelectionChangedListener(count -> updateConfirmButton(count, isNewWorkout, isAlternatives, isSession));

        binding.rvExercises.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvExercises.setAdapter(adapter);

        viewModel.getFilteredExercises().observe(getViewLifecycleOwner(), list -> {
            List<com.example.galaw.data.local.entity.ExerciseEntity> items =
                    list != null ? list : Collections.emptyList();
            adapter.submitList(items);
            binding.tvEmptyExercises.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            updateSectionAndFilterHeader();
        });

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : "");
                updateSectionAndFilterHeader();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnTopAction.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.createExerciseFragment));
        binding.btnCustomFilter.setOnClickListener(v -> {
            viewModel.toggleCustomOnlyFilter();
            updateSectionAndFilterHeader();
        });
        binding.btnFilter.setOnClickListener(v -> showFilterBottomSheet());
        binding.btnClearFilter.setOnClickListener(v -> {
            viewModel.setFilters(null, null, false);
            updateSectionAndFilterHeader();
        });

        binding.btnConfirmSelection.setOnClickListener(v -> handleConfirm(isNewWorkout, isAlternatives, isSession));

        updateConfirmButton(adapter.getSelectedCount(), isNewWorkout, isAlternatives, isSession);
        updateSectionAndFilterHeader();
    }

    private String resolveTitle(@NonNull String mode) {
        switch (mode) {
            case "new_workout":
                return getString(R.string.new_workout_title);
            case "alternatives":
                return "Alternative Exercises";
            case "replace":
                return "Replace Exercise";
            case "session":
                return "Add Exercises";
            default:
                return getString(R.string.add_exercises_title);
        }
    }

    private void updateSectionAndFilterHeader() {
        if (binding == null) {
            return;
        }
        String query = binding.etSearch.getText() != null
                ? binding.etSearch.getText().toString().trim()
                : "";
        boolean hasFilters = viewModel.hasActiveFilters();
        boolean customOnly = viewModel.isCustomOnlyFilter();
        updateCustomFilterButton(customOnly);
        binding.recentSectionHeader.setVisibility(query.isEmpty() && !hasFilters ? View.VISIBLE : View.GONE);

        if (hasFilters) {
            List<String> parts = new ArrayList<>();
            if (viewModel.getCategoryFilter() != null) {
                parts.add(viewModel.getCategoryFilter());
            }
            if (viewModel.getEquipmentFilter() != null) {
                parts.add(viewModel.getEquipmentFilter());
            }
            if (customOnly) {
                parts.add("Custom");
            }
            binding.activeFilterRow.setVisibility(View.VISIBLE);
            binding.tvActiveFilterLabel.setText("Filtered: " + String.join(" • ", parts));
            binding.btnFilter.setColorFilter(ContextCompat.getColor(requireContext(), R.color.red_primary));
        } else {
            binding.activeFilterRow.setVisibility(View.GONE);
            binding.btnFilter.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_primary));
        }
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

    private void updateConfirmButton(int count, boolean isNewWorkout, boolean isAlternatives, boolean isSession) {
        if (binding == null) {
            return;
        }
        if (isAlternatives) {
            binding.btnConfirmSelection.setVisibility(View.VISIBLE);
            binding.btnConfirmSelection.setText(count > 0
                    ? "Save Alternative Exercises (" + count + ")"
                    : "Save Alternative Exercises");
            return;
        }
        if (count <= 0) {
            binding.btnConfirmSelection.setVisibility(View.GONE);
            return;
        }
        binding.btnConfirmSelection.setVisibility(View.VISIBLE);
        if (isNewWorkout) {
            binding.btnConfirmSelection.setText("Add Workout (" + count + ")");
        } else if (isSession) {
            binding.btnConfirmSelection.setText("Add to Session (" + count + ")");
        } else {
            binding.btnConfirmSelection.setText("Add Exercises (" + count + ")");
        }
    }

    private void handleConfirm(boolean isNewWorkout, boolean isAlternatives, boolean isSession) {
        ArrayList<String> selected = adapter.getSelectedIds();
        if (isNewWorkout) {
            if (selected.isEmpty()) {
                return;
            }
            if (cachedFolders.isEmpty()) {
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Create a Folder First")
                        .setMessage("Create a folder to organize your new workout.")
                        .setPositiveButton("Create Folder", (d, w) -> showCreateFolderForWorkoutDialog(selected))
                        .setNegativeButton("Cancel", null)
                        .show();
                return;
            }
            showAddWorkoutToFolderDialog(selected);
            return;
        }
        if (isAlternatives) {
            Bundle result = new Bundle();
            result.putStringArrayList(ExerciseMetadataFragment.EXTRA_ALTERNATIVE_IDS, selected);
            getParentFragmentManager().setFragmentResult(ExerciseMetadataFragment.RESULT_ALTERNATIVES_KEY, result);
            Navigation.findNavController(requireView()).navigateUp();
            return;
        }
        if (selected.isEmpty()) {
            Toast.makeText(requireContext(), "Select at least one exercise", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isSession) {
            Bundle res = new Bundle();
            res.putStringArrayList(com.example.galaw.ui.session.ActiveWorkoutFragment.EXTRA_EXERCISE_IDS, selected);
            res.putString(com.example.galaw.ui.session.ActiveWorkoutFragment.EXTRA_EXERCISE_ID, selected.get(0));
            getParentFragmentManager().setFragmentResult(
                    com.example.galaw.ui.session.ActiveWorkoutFragment.RESULT_SESSION_EXERCISE_KEY,
                    res
            );
            Navigation.findNavController(requireView()).navigateUp();
            return;
        }
        if (!templateId.isEmpty()) {
            viewModel.addExercisesToTemplate(templateId, selected);
            Navigation.findNavController(requireView()).navigateUp();
        }
    }

    private void showCreateFolderForWorkoutDialog(@NonNull ArrayList<String> selectedExerciseIds) {
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogNewFolderBinding fBinding = DialogNewFolderBinding.inflate(LayoutInflater.from(requireContext()));
        dialog.setContentView(fBinding.getRoot());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        fBinding.tvDialogTitle.setText(R.string.new_folder_title);
        fBinding.tvDialogSubtitle.setText(R.string.new_folder_subtitle);
        fBinding.btnCreate.setText(R.string.action_create);
        fBinding.btnCancel.setOnClickListener(v -> dialog.dismiss());
        fBinding.btnCreate.setOnClickListener(v -> {
            String folderName = fBinding.etFolderName.getText() != null
                    ? fBinding.etFolderName.getText().toString().trim()
                    : "";
            if (folderName.isEmpty()) {
                Toast.makeText(requireContext(), "Enter a folder name", Toast.LENGTH_SHORT).show();
                fBinding.etFolderName.requestFocus();
                return;
            }
            dialog.dismiss();
            viewModel.createFolderAndAddWorkout(folderName, selectedExerciseIds, newTemplateId -> {
                if (!isAdded()) {
                    return;
                }
                Toast.makeText(requireContext(), "Added to " + folderName, Toast.LENGTH_SHORT).show();
                NavController nav = Navigation.findNavController(requireView());
                Bundle args = new Bundle();
                args.putString("templateId", newTemplateId);
                NavOptions opts = new NavOptions.Builder()
                        .setPopUpTo(R.id.exercisePickerFragment, true)
                        .build();
                nav.navigate(R.id.workoutDetailFragment, args, opts);
            });
        });

        dialog.show();
        fBinding.etFolderName.requestFocus();
    }

    private void showAddWorkoutToFolderDialog(@NonNull ArrayList<String> selectedExerciseIds) {
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogNewWorkoutBinding dBinding = DialogNewWorkoutBinding.inflate(LayoutInflater.from(requireContext()));
        dialog.setContentView(dBinding.getRoot());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        int count = selectedExerciseIds.size();
        dBinding.tvSelectedCount.setText(count + (count == 1 ? " exercise selected" : " exercises selected"));

        List<String> folderNames = new ArrayList<>(cachedFolders.size());
        for (WorkoutFolderEntity f : cachedFolders) {
            folderNames.add(f.name);
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                folderNames
        );
        dBinding.spinnerFolder.setAdapter(spinnerAdapter);
        if (!cachedFolders.isEmpty()) {
            dBinding.spinnerFolder.setSelection(0);
        }

        dBinding.btnCancel.setOnClickListener(v -> dialog.dismiss());
        dBinding.btnCreate.setOnClickListener(v -> {
            int sel = dBinding.spinnerFolder.getSelectedItemPosition();
            if (sel < 0 || sel >= cachedFolders.size()) {
                return;
            }
            WorkoutFolderEntity chosenFolder = cachedFolders.get(sel);
            dialog.dismiss();
            viewModel.addWorkoutToFolder(chosenFolder, selectedExerciseIds, newTemplateId -> {
                if (!isAdded()) {
                    return;
                }
                Toast.makeText(requireContext(), "Added to " + chosenFolder.name, Toast.LENGTH_SHORT).show();
                NavController nav = Navigation.findNavController(requireView());
                Bundle args = new Bundle();
                args.putString("templateId", newTemplateId);
                NavOptions opts = new NavOptions.Builder()
                        .setPopUpTo(R.id.exercisePickerFragment, true)
                        .build();
                nav.navigate(R.id.workoutDetailFragment, args, opts);
            });
        });

        dialog.show();
    }

    private void showFilterBottomSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        BottomSheetExerciseFilterBinding fBinding =
                BottomSheetExerciseFilterBinding.inflate(LayoutInflater.from(requireContext()));
        sheet.setContentView(fBinding.getRoot());

        fBinding.switchCustomOnly.setChecked(viewModel.isCustomOnlyFilter());

        List<String> cats = new ArrayList<>();
        cats.add("All");
        cats.addAll(ExerciseFormOptions.CATEGORIES);
        String currentCat = viewModel.getCategoryFilter();
        for (String c : cats) {
            Chip chip = createFilterChip(c, "All".equals(c) ? currentCat == null : c.equalsIgnoreCase(currentCat));
            fBinding.chipGroupCategory.addView(chip);
        }

        List<String> equips = new ArrayList<>();
        equips.add("All");
        equips.addAll(ExerciseFormOptions.EQUIPMENT_PRESETS);
        String currentEquip = viewModel.getEquipmentFilter();
        for (String eq : equips) {
            Chip chip = createFilterChip(eq, "All".equals(eq) ? currentEquip == null : eq.equalsIgnoreCase(currentEquip));
            fBinding.chipGroupEquipment.addView(chip);
        }

        fBinding.btnResetFilters.setOnClickListener(v -> {
            viewModel.setFilters(null, null, false);
            updateSectionAndFilterHeader();
            sheet.dismiss();
        });

        fBinding.btnApplyFilters.setOnClickListener(v -> {
            String selectedCat = getSelectedChipLabel(fBinding.chipGroupCategory);
            String selectedEquip = getSelectedChipLabel(fBinding.chipGroupEquipment);
            if ("All".equals(selectedCat)) {
                selectedCat = null;
            }
            if ("All".equals(selectedEquip)) {
                selectedEquip = null;
            }
            viewModel.setFilters(selectedCat, selectedEquip, fBinding.switchCustomOnly.isChecked());
            updateSectionAndFilterHeader();
            sheet.dismiss();
        });

        sheet.show();
    }

    private Chip createFilterChip(@NonNull String label, boolean checked) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setChipBackgroundColorResource(checked ? R.color.red_badge_bg : R.color.surface_elevated);
        chip.setChipStrokeColorResource(checked ? R.color.red_primary : R.color.border_subtle);
        chip.setChipStrokeWidth(2f);
        chip.setTextColor(ContextCompat.getColor(
                requireContext(), checked ? R.color.red_soft_text : R.color.text_primary
        ));
        chip.setOnCheckedChangeListener((btn, isChecked) -> {
            chip.setChipBackgroundColorResource(isChecked ? R.color.red_badge_bg : R.color.surface_elevated);
            chip.setChipStrokeColorResource(isChecked ? R.color.red_primary : R.color.border_subtle);
            chip.setTextColor(ContextCompat.getColor(
                    requireContext(), isChecked ? R.color.red_soft_text : R.color.text_primary
            ));
        });
        return chip;
    }

    @Nullable
    private String getSelectedChipLabel(@NonNull com.google.android.material.chip.ChipGroup group) {
        int id = group.getCheckedChipId();
        if (id == View.NO_ID) {
            return null;
        }
        Chip c = group.findViewById(id);
        return c != null ? c.getText().toString() : null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
