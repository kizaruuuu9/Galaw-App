package com.example.galaw.ui.workouts;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.databinding.FragmentExerciseMetadataBinding;
import com.example.galaw.ui.common.FormatUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;

public class ExerciseMetadataFragment extends Fragment {

    public static final String RESULT_ALTERNATIVES_KEY = "alternatives_result";
    public static final String EXTRA_ALTERNATIVE_IDS = "alternative_ids";

    private FragmentExerciseMetadataBinding binding;
    private ExerciseMetadataViewModel viewModel;
    private String templateExerciseId = "";
    private TemplateExerciseEntity currentEntity;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentExerciseMetadataBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            templateExerciseId = getArguments().getString("templateExerciseId", "");
            String exerciseName = getArguments().getString("exerciseName", "");
            binding.tvExerciseTitle.setText(exerciseName);
        }

        viewModel = new ViewModelProvider(this).get(ExerciseMetadataViewModel.class);

        getParentFragmentManager().setFragmentResultListener(
                RESULT_ALTERNATIVES_KEY,
                getViewLifecycleOwner(),
                (requestKey, bundle) -> {
                    ArrayList<String> selected = bundle.getStringArrayList(EXTRA_ALTERNATIVE_IDS);
                    if (currentEntity != null && selected != null) {
                        viewModel.updateAlternatives(currentEntity, selected);
                    }
                }
        );

        viewModel.observeTemplateExercise(templateExerciseId).observe(getViewLifecycleOwner(), entity -> {
            currentEntity = entity;
            if (entity == null) {
                return;
            }
            binding.tvValSets.setText(String.valueOf(entity.targetSets));
            binding.tvValReps.setText(FormatUtils.formatRepRange(entity.repMin, entity.repMax));

            boolean defaultRir = entity.targetRir == null;
            binding.tvRirDefaultBadge.setVisibility(defaultRir ? View.VISIBLE : View.GONE);
            binding.tvValRir.setText(String.valueOf(defaultRir ? 1 : entity.targetRir));

            binding.tvValRest.setText(FormatUtils.formatRestDuration(entity.restSeconds));

            boolean defaultTempo = entity.tempo == null || entity.tempo.isEmpty();
            binding.tvTempoDefaultBadge.setVisibility(defaultTempo ? View.VISIBLE : View.GONE);
            binding.tvValTempo.setText(defaultTempo ? "3-0-1-0" : entity.tempo);

            int altCount = entity.alternativeExerciseIds.size();
            if (altCount == 0) {
                binding.tvValAlternatives.setText(R.string.configure_alternatives_hint);
                binding.tvValAlternatives.setTextColor(requireContext().getColor(R.color.text_muted));
            } else {
                binding.tvValAlternatives.setText(altCount + " configured");
                binding.tvValAlternatives.setTextColor(requireContext().getColor(R.color.red_soft_text));
            }

            if (entity.notes == null || entity.notes.isEmpty()) {
                binding.tvValNotes.setText(R.string.notes_placeholder);
                binding.tvValNotes.setTextColor(requireContext().getColor(R.color.text_muted));
            } else {
                binding.tvValNotes.setText(entity.notes);
                binding.tvValNotes.setTextColor(requireContext().getColor(R.color.text_secondary));
            }

            binding.switchUnilateral.setOnCheckedChangeListener(null);
            binding.switchUnilateral.setChecked(entity.isUnilateral == 1);
            binding.switchUnilateral.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (currentEntity != null) {
                    viewModel.updateUnilateral(currentEntity, isChecked);
                }
            });
        });

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnMore.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(requireContext(), v);
            menu.getMenu().add(0, 1, 0, "Reset to Defaults");
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1 && currentEntity != null) {
                    viewModel.resetDefaults(currentEntity);
                    return true;
                }
                return false;
            });
            menu.show();
        });

        binding.rowSets.setOnClickListener(v -> showSetsDialog());
        binding.rowReps.setOnClickListener(v -> showRepsDialog());
        binding.rowRir.setOnClickListener(v -> showRirDialog());
        binding.rowRest.setOnClickListener(v -> showRestDialog());
        binding.rowTempo.setOnClickListener(v -> showTempoDialog());
        binding.rowAlternatives.setOnClickListener(v -> openAlternativesPicker());
        binding.rowNotes.setOnClickListener(v -> showNotesDialog());
        binding.rowUnilateral.setOnClickListener(v -> binding.switchUnilateral.toggle());
    }

    private void showSetsDialog() {
        if (currentEntity == null) return;
        EditText input = makeNumberInput(String.valueOf(currentEntity.targetSets));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_sets)
                .setView(wrapInput(input))
                .setPositiveButton("Save", (d, w) -> {
                    int val = parsePositiveInt(input.getText().toString(), currentEntity.targetSets);
                    viewModel.updateSets(currentEntity, val);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRepsDialog() {
        if (currentEntity == null) return;
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etMin = makeNumberInput(String.valueOf(currentEntity.repMin));
        etMin.setHint("Min");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etMin.setLayoutParams(lp);

        EditText etMax = makeNumberInput(String.valueOf(currentEntity.repMax));
        etMax.setHint("Max");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMarginStart(pad / 2);
        etMax.setLayoutParams(lp2);

        layout.addView(etMin);
        layout.addView(etMax);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_repetitions)
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    int min = parsePositiveInt(etMin.getText().toString(), currentEntity.repMin);
                    int max = parsePositiveInt(etMax.getText().toString(), min);
                    viewModel.updateReps(currentEntity, min, max);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRirDialog() {
        if (currentEntity == null) return;
        String current = currentEntity.targetRir != null ? String.valueOf(currentEntity.targetRir) : "";
        EditText input = makeNumberInput(current);
        input.setHint("0–5 (blank for Default)");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_rir)
                .setView(wrapInput(input))
                .setPositiveButton("Save", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    Integer rir = raw.isEmpty() ? null : Math.max(0, Math.min(10, parsePositiveInt(raw, 1)));
                    viewModel.updateRir(currentEntity, rir);
                })
                .setNeutralButton("Use Default", (d, w) -> viewModel.updateRir(currentEntity, null))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRestDialog() {
        if (currentEntity == null) return;
        final String[] labels = {"30 seconds", "1 minute", "90 seconds", "2 minutes", "3 minutes", "4 minutes"};
        final int[] seconds = {30, 60, 90, 120, 180, 240};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_rest_period)
                .setItems(labels, (d, which) -> viewModel.updateRest(currentEntity, seconds[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showTempoDialog() {
        if (currentEntity == null) return;
        EditText input = new EditText(requireContext());
        input.setText(currentEntity.tempo != null ? currentEntity.tempo : "");
        input.setHint("e.g. 3-0-1-0");
        input.setTextColor(requireContext().getColor(R.color.text_primary));
        input.setHintTextColor(requireContext().getColor(R.color.text_muted));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_tempo)
                .setView(wrapInput(input))
                .setPositiveButton("Save", (d, w) -> viewModel.updateTempo(currentEntity, input.getText().toString()))
                .setNeutralButton("Use Default", (d, w) -> viewModel.updateTempo(currentEntity, null))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showNotesDialog() {
        if (currentEntity == null) return;
        EditText input = new EditText(requireContext());
        input.setText(currentEntity.notes != null ? currentEntity.notes : "");
        input.setHint(R.string.notes_placeholder);
        input.setMinLines(3);
        input.setTextColor(requireContext().getColor(R.color.text_primary));
        input.setHintTextColor(requireContext().getColor(R.color.text_muted));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.label_notes)
                .setView(wrapInput(input))
                .setPositiveButton("Save", (d, w) -> viewModel.updateNotes(currentEntity, input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openAlternativesPicker() {
        if (currentEntity == null) return;
        Bundle args = new Bundle();
        args.putString("mode", "alternatives");
        args.putString("templateId", currentEntity.templateId);
        args.putStringArrayList("selectedIds", new ArrayList<>(currentEntity.alternativeExerciseIds));
        Navigation.findNavController(requireView()).navigate(R.id.exercisePickerFragment, args);
    }

    private EditText makeNumberInput(String value) {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(value);
        input.setTextColor(requireContext().getColor(R.color.text_primary));
        input.setHintTextColor(requireContext().getColor(R.color.text_muted));
        return input;
    }

    private LinearLayout wrapInput(View child) {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(child, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return container;
    }

    private static int parsePositiveInt(String text, int fallback) {
        try {
            int v = Integer.parseInt(text.trim());
            return Math.max(0, v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
