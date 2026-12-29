package com.example.galaw.ui.exercises;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.databinding.FragmentCreateExerciseBinding;
import com.example.galaw.databinding.ItemCreateExerciseOptionBinding;
import com.example.galaw.databinding.ItemCreateExerciseSuggestionBinding;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Deep custom exercise creation flow supporting:
 * 1. Name step with live Suggestions + Wizard launcher
 * 2. Full Exercise Form (Required: Name, Category; Optional: Muscles, Type, Equipment, Profile, Position, Unilateral, Alternating, Track Bodyweight)
 * 3. Dedicated option selection screens (including Profile and Position)
 */
public class CreateExerciseFragment extends Fragment {

    public static final String RESULT_CREATED_EXERCISE_KEY = "create_exercise_result";
    public static final String EXTRA_CREATED_EXERCISE_ID = "created_exercise_id";

    private enum ScreenStep {
        NAME,
        FORM,
        CATEGORY,
        PRIMARY_MUSCLES,
        SECONDARY_MUSCLES,
        EXERCISE_TYPE,
        EQUIPMENT,
        PROFILE,
        POSITION
    }

    private static final ScreenStep[] WIZARD_SEQUENCE = new ScreenStep[]{
            ScreenStep.CATEGORY,
            ScreenStep.PRIMARY_MUSCLES,
            ScreenStep.SECONDARY_MUSCLES,
            ScreenStep.EXERCISE_TYPE,
            ScreenStep.EQUIPMENT,
            ScreenStep.PROFILE,
            ScreenStep.POSITION
    };

    private FragmentCreateExerciseBinding binding;
    private CreateExerciseViewModel viewModel;
    private ScreenStep currentStep = ScreenStep.NAME;
    private boolean wizardMode = false;
    private int wizardIndex = 0;

    private SuggestionAdapter suggestionAdapter;
    private OptionAdapter optionAdapter;
    private boolean savingInProgress = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCreateExerciseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CreateExerciseViewModel.class);

        setupNameStep();
        setupFormStep();
        setupOptionsStep();
        setupBackHandling();

        String editExerciseId = getArguments() != null ? getArguments().getString("exerciseId", "") : "";
        if (!editExerciseId.isEmpty()) {
            binding.tvTopTitle.setText(R.string.edit_exercise);
            binding.btnWizard.setVisibility(View.GONE);
            showStep(ScreenStep.FORM);
            viewModel.observeExerciseForEdit(editExerciseId).observe(getViewLifecycleOwner(), entity -> {
                if (entity != null && viewModel.populateForEditIfNeeded(entity)) {
                    binding.etExerciseName.setText(viewModel.getName());
                    binding.etExerciseName.setSelection(binding.etExerciseName.getText().length());
                    refreshFormSummary();
                }
            });
        } else {
            binding.tvTopTitle.setText(R.string.create_exercise_title);
            showStep(ScreenStep.NAME);
        }
    }

    private void setupBackHandling() {
        View.OnClickListener backAction = v -> handleStepBack();
        binding.btnBack.setOnClickListener(backAction);
        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        handleStepBack();
                    }
                }
        );
    }

    private void handleStepBack() {
        if (currentStep == ScreenStep.NAME) {
            hideKeyboard();
            if (viewModel.isEditMode()) {
                showStep(ScreenStep.FORM);
            } else {
                Navigation.findNavController(requireView()).navigateUp();
            }
            return;
        }
        if (currentStep == ScreenStep.FORM) {
            wizardMode = false;
            if (viewModel.isEditMode()) {
                hideKeyboard();
                Navigation.findNavController(requireView()).navigateUp();
            } else {
                showStep(ScreenStep.NAME);
            }
            return;
        }
        if (wizardMode) {
            if (wizardIndex > 0) {
                wizardIndex--;
                showStep(WIZARD_SEQUENCE[wizardIndex]);
            } else {
                wizardMode = false;
                showStep(ScreenStep.NAME);
            }
            return;
        }
        showStep(ScreenStep.FORM);
    }

    private void setupNameStep() {
        suggestionAdapter = new SuggestionAdapter(exercise -> {
            hideKeyboard();
            wizardMode = false;
            viewModel.applyTemplateFromSuggestion(exercise);
            binding.etExerciseName.setText(viewModel.getName());
            binding.etExerciseName.setSelection(binding.etExerciseName.getText().length());
            showStep(ScreenStep.FORM);
        });
        binding.rvNameSuggestions.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvNameSuggestions.setAdapter(suggestionAdapter);

        binding.etExerciseName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String text = s != null ? s.toString() : "";
                viewModel.setName(text);
                updateNameStepButtons();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        viewModel.getSuggestions().observe(getViewLifecycleOwner(), list -> {
            List<ExerciseEntity> items = list != null ? list : Collections.emptyList();
            suggestionAdapter.submitList(items);
            binding.tvSuggestionsLabel.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        });

        viewModel.getExactDuplicateExists().observe(getViewLifecycleOwner(), exists ->
                binding.tvDuplicateWarning.setVisibility(Boolean.TRUE.equals(exists) ? View.VISIBLE : View.GONE));

        binding.btnNameContinue.setOnClickListener(v -> {
            if (viewModel.getName().isEmpty()) {
                Toast.makeText(requireContext(), "Enter an exercise name", Toast.LENGTH_SHORT).show();
                binding.etExerciseName.requestFocus();
                return;
            }
            hideKeyboard();
            wizardMode = false;
            showStep(ScreenStep.FORM);
        });

        binding.btnWizard.setOnClickListener(v -> {
            if (viewModel.getName().isEmpty()) {
                Toast.makeText(requireContext(), "Enter an exercise name to start the Wizard", Toast.LENGTH_SHORT).show();
                binding.etExerciseName.requestFocus();
                return;
            }
            hideKeyboard();
            wizardMode = true;
            wizardIndex = 0;
            showStep(WIZARD_SEQUENCE[0]);
        });

        updateNameStepButtons();
    }

    private void updateNameStepButtons() {
        boolean hasName = !viewModel.getName().isEmpty();
        binding.btnNameContinue.setEnabled(hasName);
        binding.btnNameContinue.setAlpha(hasName ? 1f : 0.45f);
    }

    private void setupFormStep() {
        binding.cardName.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.NAME);
        });
        binding.cardCategory.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.CATEGORY);
        });
        binding.cardPrimaryMuscles.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.PRIMARY_MUSCLES);
        });
        binding.cardSecondaryMuscles.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.SECONDARY_MUSCLES);
        });
        binding.cardExerciseType.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.EXERCISE_TYPE);
        });
        binding.cardEquipment.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.EQUIPMENT);
        });
        binding.cardProfile.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.PROFILE);
        });
        binding.cardPosition.setOnClickListener(v -> {
            wizardMode = false;
            showStep(ScreenStep.POSITION);
        });
        binding.cardUnilateral.setOnClickListener(v -> {
            viewModel.isUnilateral = !viewModel.isUnilateral;
            refreshFormSummary();
        });
        binding.cardAlternating.setOnClickListener(v -> {
            viewModel.isAlternating = !viewModel.isAlternating;
            refreshFormSummary();
        });
        binding.cardTrackBodyweight.setOnClickListener(v -> {
            viewModel.trackBodyweight = !viewModel.trackBodyweight;
            refreshFormSummary();
        });

        binding.btnSave.setOnClickListener(v -> {
            if (!viewModel.isValidToSave() || savingInProgress) {
                Toast.makeText(requireContext(), "Name and Category are required", Toast.LENGTH_SHORT).show();
                return;
            }
            savingInProgress = true;
            binding.btnSave.setEnabled(false);
            viewModel.saveCustomExercise(entity -> {
                if (!isAdded()) {
                    return;
                }
                Bundle result = new Bundle();
                result.putString(EXTRA_CREATED_EXERCISE_ID, entity.id);
                getParentFragmentManager().setFragmentResult(RESULT_CREATED_EXERCISE_KEY, result);
                Toast.makeText(requireContext(), "Saved " + entity.name, Toast.LENGTH_SHORT).show();
                Navigation.findNavController(requireView()).navigateUp();
            });
        });
    }

    private void setupOptionsStep() {
        optionAdapter = new OptionAdapter();
        binding.rvOptions.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvOptions.setAdapter(optionAdapter);

        binding.btnUseCustomEquipment.setOnClickListener(v -> {
            String custom = binding.etCustomEquipment.getText() != null
                    ? binding.etCustomEquipment.getText().toString().trim()
                    : "";
            if (custom.isEmpty()) {
                return;
            }
            hideKeyboard();
            viewModel.equipment = custom;
            advanceFromOptionStep();
        });

        binding.btnSkip.setOnClickListener(v -> advanceFromOptionStep());
        binding.btnDoneStep.setOnClickListener(v -> advanceFromOptionStep());
    }

    private void advanceFromOptionStep() {
        hideKeyboard();
        if (wizardMode) {
            if (wizardIndex < WIZARD_SEQUENCE.length - 1) {
                wizardIndex++;
                showStep(WIZARD_SEQUENCE[wizardIndex]);
            } else {
                wizardMode = false;
                showStep(ScreenStep.FORM);
            }
        } else {
            showStep(ScreenStep.FORM);
        }
    }

    private void showStep(@NonNull ScreenStep step) {
        currentStep = step;
        binding.stepNameContainer.setVisibility(step == ScreenStep.NAME ? View.VISIBLE : View.GONE);
        binding.stepFormContainer.setVisibility(step == ScreenStep.FORM ? View.VISIBLE : View.GONE);
        boolean isOptionStep = step != ScreenStep.NAME && step != ScreenStep.FORM;
        binding.stepOptionsContainer.setVisibility(isOptionStep ? View.VISIBLE : View.GONE);

        binding.btnSave.setVisibility(step == ScreenStep.FORM ? View.VISIBLE : View.GONE);
        boolean isMultiMuscle = step == ScreenStep.PRIMARY_MUSCLES || step == ScreenStep.SECONDARY_MUSCLES;
        binding.btnDoneStep.setVisibility(isMultiMuscle ? View.VISIBLE : View.GONE);
        boolean isOptionalWizardStep = wizardMode && step != ScreenStep.CATEGORY && isOptionStep;
        binding.btnSkip.setVisibility(isOptionalWizardStep ? View.VISIBLE : View.GONE);

        if (wizardMode && isOptionStep) {
            binding.tvWizardStepBadge.setVisibility(View.VISIBLE);
            binding.tvWizardStepBadge.setText("Step " + (wizardIndex + 1) + " of " + WIZARD_SEQUENCE.length);
        } else {
            binding.tvWizardStepBadge.setVisibility(View.GONE);
        }

        binding.customEquipmentContainer.setVisibility(step == ScreenStep.EQUIPMENT ? View.VISIBLE : View.GONE);

        if (step == ScreenStep.FORM) {
            refreshFormSummary();
            return;
        }
        if (!isOptionStep) {
            return;
        }

        switch (step) {
            case CATEGORY:
                binding.tvOptionTitle.setText("Category");
                binding.tvOptionSubtitle.setText("Select the primary training category for this movement.");
                optionAdapter.bindSingleSelect(
                        ExerciseFormOptions.CATEGORIES,
                        viewModel.category,
                        value -> {
                            viewModel.category = value;
                            advanceFromOptionStep();
                        }
                );
                break;

            case PRIMARY_MUSCLES:
                binding.tvOptionTitle.setText("Primary Muscle Groups");
                binding.tvOptionSubtitle.setText("Select the main muscles targeted by this exercise.");
                optionAdapter.bindMultiSelect(
                        new ArrayList<>(ExerciseFormOptions.MUSCLE_OPTIONS.keySet()),
                        ExerciseFormOptions.MUSCLE_OPTIONS,
                        viewModel.primaryMuscles
                );
                break;

            case SECONDARY_MUSCLES:
                binding.tvOptionTitle.setText("Secondary Muscle Groups");
                binding.tvOptionSubtitle.setText("Select assisting muscles involved during the movement.");
                optionAdapter.bindMultiSelect(
                        new ArrayList<>(ExerciseFormOptions.MUSCLE_OPTIONS.keySet()),
                        ExerciseFormOptions.MUSCLE_OPTIONS,
                        viewModel.secondaryMuscles
                );
                break;

            case EXERCISE_TYPE:
                binding.tvOptionTitle.setText("Exercise Type");
                binding.tvOptionSubtitle.setText("Choose how sets and resistance are tracked for this exercise.");
                optionAdapter.bindSingleSelect(
                        ExerciseFormOptions.EXERCISE_TYPES,
                        viewModel.exerciseType,
                        value -> {
                            viewModel.exerciseType = value;
                            advanceFromOptionStep();
                        }
                );
                break;

            case EQUIPMENT:
                binding.tvOptionTitle.setText("Equipment");
                binding.tvOptionSubtitle.setText("Select standard equipment or enter a custom machine/attachment.");
                binding.etCustomEquipment.setText(viewModel.equipment != null ? viewModel.equipment : "");
                optionAdapter.bindSingleSelect(
                        ExerciseFormOptions.EQUIPMENT_PRESETS,
                        viewModel.equipment,
                        value -> {
                            viewModel.equipment = value;
                            advanceFromOptionStep();
                        }
                );
                break;

            case PROFILE:
                binding.tvOptionTitle.setText(R.string.profile_title);
                binding.tvOptionSubtitle.setText(R.string.profile_subtitle);
                optionAdapter.bindSingleSelect(
                        ExerciseFormOptions.PROFILES,
                        viewModel.profile,
                        value -> {
                            viewModel.profile = value;
                            advanceFromOptionStep();
                        }
                );
                break;

            case POSITION:
                binding.tvOptionTitle.setText(R.string.position_title);
                binding.tvOptionSubtitle.setText(R.string.position_subtitle);
                optionAdapter.bindSingleSelect(
                        ExerciseFormOptions.POSITIONS,
                        viewModel.position,
                        value -> {
                            viewModel.position = value;
                            advanceFromOptionStep();
                        }
                );
                break;

            default:
                break;
        }
    }

    private void refreshFormSummary() {
        String name = viewModel.getName();
        binding.tvFormExerciseName.setText(name.isEmpty() ? "New Exercise" : name);
        binding.tvValName.setText(name.isEmpty() ? "Enter Name" : name);

        boolean hasCategory = viewModel.category != null && !viewModel.category.trim().isEmpty();
        binding.tvValCategory.setText(hasCategory ? viewModel.category : "Select Category");
        binding.tvValCategory.setTextColor(ContextCompat.getColor(
                requireContext(), hasCategory ? R.color.text_primary : R.color.text_secondary
        ));

        String primaryText = ExerciseFormOptions.formatMuscleList(viewModel.primaryMuscles);
        binding.tvValPrimaryMuscles.setText(primaryText.isEmpty() ? "Select Primary Muscle Groups" : primaryText);
        binding.tvValPrimaryMuscles.setTextColor(ContextCompat.getColor(
                requireContext(), primaryText.isEmpty() ? R.color.text_secondary : R.color.text_primary
        ));

        String secondaryText = ExerciseFormOptions.formatMuscleList(viewModel.secondaryMuscles);
        binding.tvValSecondaryMuscles.setText(secondaryText.isEmpty() ? "Select Secondary Muscle Groups" : secondaryText);
        binding.tvValSecondaryMuscles.setTextColor(ContextCompat.getColor(
                requireContext(), secondaryText.isEmpty() ? R.color.text_secondary : R.color.text_primary
        ));

        binding.tvValExerciseType.setText(
                viewModel.exerciseType != null && !viewModel.exerciseType.isEmpty()
                        ? viewModel.exerciseType
                        : "Regular"
        );

        boolean hasEquip = viewModel.equipment != null && !viewModel.equipment.trim().isEmpty();
        if (hasEquip) {
            binding.tvValEquipment.setText(viewModel.equipment);
            binding.tvValEquipment.setBackgroundResource(R.drawable.bg_chip_neutral);
            int padH = (int) (10 * getResources().getDisplayMetrics().density);
            int padV = (int) (5 * getResources().getDisplayMetrics().density);
            binding.tvValEquipment.setPadding(padH, padV, padH, padV);
            binding.tvValEquipment.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        } else {
            binding.tvValEquipment.setText("Select Equipment");
            binding.tvValEquipment.setBackground(null);
            binding.tvValEquipment.setPadding(0, 0, 0, 0);
            binding.tvValEquipment.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        }

        boolean hasProfile = viewModel.profile != null && !viewModel.profile.trim().isEmpty();
        binding.tvValProfile.setText(hasProfile ? viewModel.profile : "Select Profile");
        binding.tvValProfile.setTextColor(ContextCompat.getColor(
                requireContext(), hasProfile ? R.color.text_primary : R.color.text_secondary
        ));

        boolean hasPosition = viewModel.position != null && !viewModel.position.trim().isEmpty();
        binding.tvValPosition.setText(hasPosition ? viewModel.position : "Select Position");
        binding.tvValPosition.setTextColor(ContextCompat.getColor(
                requireContext(), hasPosition ? R.color.text_primary : R.color.text_secondary
        ));

        binding.tvValUnilateral.setText(viewModel.isUnilateral ? "Yes" : "No");
        binding.tvValAlternating.setText(viewModel.isAlternating ? "Yes" : "No");
        binding.tvValTrackBodyweight.setText(viewModel.trackBodyweight ? "Yes" : "No");

        boolean canSave = viewModel.isValidToSave();
        binding.btnSave.setEnabled(canSave);
        binding.btnSave.setAlpha(canSave ? 1f : 0.45f);
    }

    private void hideKeyboard() {
        View focus = requireActivity().getCurrentFocus();
        if (focus == null) {
            focus = binding != null ? binding.getRoot() : null;
        }
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnSuggestionClick {
        void onClick(@NonNull ExerciseEntity exercise);
    }

    private static class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        private final OnSuggestionClick listener;
        private final List<ExerciseEntity> items = new ArrayList<>();

        SuggestionAdapter(OnSuggestionClick listener) {
            this.listener = listener;
        }

        void submitList(List<ExerciseEntity> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCreateExerciseSuggestionBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false
            ));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ExerciseEntity ex = items.get(position);
            holder.binding.tvSuggestionName.setText(ex.name);
            String meta = ex.equipment != null && !ex.equipment.isEmpty()
                    ? ex.category + " • " + ex.equipment
                    : ex.category;
            holder.binding.tvSuggestionMeta.setText(meta);
            holder.binding.getRoot().setOnClickListener(v -> listener.onClick(ex));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemCreateExerciseSuggestionBinding binding;

            VH(ItemCreateExerciseSuggestionBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }

    private interface OnSingleOptionSelected {
        void onSelect(@NonNull String value);
    }

    private static class OptionAdapter extends RecyclerView.Adapter<OptionAdapter.VH> {
        private final List<String> keys = new ArrayList<>();
        private java.util.Map<String, String> labels = null;
        private boolean multiSelect = false;
        private String singleSelected = null;
        private List<String> multiSelected = null;
        private OnSingleOptionSelected singleListener = null;

        void bindSingleSelect(
                @NonNull List<String> options,
                @Nullable String currentSelection,
                @NonNull OnSingleOptionSelected listener
        ) {
            this.keys.clear();
            this.keys.addAll(options);
            this.labels = null;
            this.multiSelect = false;
            this.singleSelected = currentSelection;
            this.multiSelected = null;
            this.singleListener = listener;
            notifyDataSetChanged();
        }

        void bindMultiSelect(
                @NonNull List<String> optionKeys,
                @NonNull java.util.Map<String, String> labelMap,
                @NonNull List<String> selectedList
        ) {
            this.keys.clear();
            this.keys.addAll(optionKeys);
            this.labels = labelMap;
            this.multiSelect = true;
            this.singleSelected = null;
            this.multiSelected = selectedList;
            this.singleListener = null;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCreateExerciseOptionBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false
            ));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String key = keys.get(position);
            String label = labels != null ? labels.getOrDefault(key, key) : key;
            holder.binding.tvOptionLabel.setText(label);

            boolean isSelected = multiSelect
                    ? (multiSelected != null && multiSelected.contains(key))
                    : (singleSelected != null && singleSelected.equalsIgnoreCase(key));

            holder.binding.cardOption.setBackgroundResource(
                    isSelected ? R.drawable.bg_card_selected : R.drawable.bg_card_surface
            );
            holder.binding.ivOptionCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);

            holder.binding.getRoot().setOnClickListener(v -> {
                if (multiSelect && multiSelected != null) {
                    if (multiSelected.contains(key)) {
                        multiSelected.remove(key);
                    } else {
                        multiSelected.add(key);
                    }
                    notifyItemChanged(holder.getBindingAdapterPosition());
                } else if (singleListener != null) {
                    singleListener.onSelect(key);
                }
            });
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemCreateExerciseOptionBinding binding;

            VH(ItemCreateExerciseOptionBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
