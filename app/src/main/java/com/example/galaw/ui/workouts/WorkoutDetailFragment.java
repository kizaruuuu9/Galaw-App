package com.example.galaw.ui.workouts;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.databinding.FragmentWorkoutDetailBinding;
import com.example.galaw.databinding.PopupExerciseActionsBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Collections;
import java.util.List;

public class WorkoutDetailFragment extends Fragment implements TemplateExerciseAdapter.Listener {

    private FragmentWorkoutDetailBinding binding;
    private WorkoutDetailViewModel viewModel;
    private TemplateExerciseAdapter adapter;
    private ItemTouchHelper itemTouchHelper;
    private String templateId = "";
    private WorkoutTemplateEntity currentTemplate;
    private List<WorkoutDetailViewModel.MuscleBreakdownItem> latestBreakdown = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWorkoutDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            templateId = getArguments().getString("templateId", "");
        }
        viewModel = new ViewModelProvider(this).get(WorkoutDetailViewModel.class);

        adapter = new TemplateExerciseAdapter(this);
        binding.rvTemplateExercises.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTemplateExercises.setAdapter(adapter);

        itemTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0
        ) {
            private boolean moved = false;

            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                moved = true;
                adapter.onItemMove(viewHolder.getBindingAdapterPosition(), target.getBindingAdapterPosition());
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {}

            @Override
            public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                if (moved) {
                    moved = false;
                    viewModel.saveReordered(templateId, adapter.getOrderedIds());
                }
            }
        });
        itemTouchHelper.attachToRecyclerView(binding.rvTemplateExercises);

        viewModel.observeTemplate(templateId).observe(getViewLifecycleOwner(), template -> {
            currentTemplate = template;
            if (template == null) {
                return;
            }
            binding.tvToolbarTitle.setText(template.name);
            if (template.splitTag != null && !template.splitTag.trim().isEmpty()) {
                binding.tvSplitPill.setVisibility(View.VISIBLE);
                binding.tvSplitPill.setText(template.splitTag);
            } else {
                binding.tvSplitPill.setVisibility(View.GONE);
            }
        });

        viewModel.observeExercises(templateId).observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list != null ? list : Collections.emptyList());
        });

        viewModel.observeBreakdown(templateId).observe(getViewLifecycleOwner(), summary -> {
            if (summary == null) {
                return;
            }
            binding.tvMetricExercises.setText(String.valueOf(summary.exerciseCount));
            binding.tvMetricSets.setText(String.valueOf(summary.workingSets));
            binding.tvMetricReps.setText(summary.totalRepsLabel);
            binding.tvMetricMuscles.setText(String.valueOf(summary.muscleGroupCount));
            binding.tvMuscleSummary.setText(summary.muscleSummaryLine);
            latestBreakdown = summary.muscleBreakdown;
        });

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnToolbarMore.setOnClickListener(this::showToolbarMenu);
        binding.btnSeeBreakdown.setOnClickListener(v -> {
            WorkoutBreakdownBottomSheet sheet = new WorkoutBreakdownBottomSheet();
            sheet.setBreakdownItems(latestBreakdown);
            sheet.show(getChildFragmentManager(), "breakdown_sheet");
        });
        binding.btnAddExerciseInline.setOnClickListener(v -> openExercisePicker("add", null));

        binding.btnStart.setOnClickListener(v -> {
            String fallbackName = currentTemplate != null ? currentTemplate.name : "Workout";
            com.example.galaw.ui.session.SessionLaunchHelper.launchTemplateWorkout(
                    requireActivity(),
                    Navigation.findNavController(v),
                    templateId,
                    fallbackName
            );
        });
        binding.btnSchedule.setOnClickListener(v -> showScheduleDialog());
    }

    private void showToolbarMenu(@NonNull View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, R.string.add_exercise);
        menu.getMenu().add(0, 2, 1, "Rename Workout");
        menu.getMenu().add(0, 3, 2, "Duplicate Workout");
        menu.getMenu().add(0, 4, 3, "Delete Workout");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    openExercisePicker("add", null);
                    return true;
                case 2:
                    showRenameDialog();
                    return true;
                case 3:
                    viewModel.duplicateTemplate(templateId);
                    Toast.makeText(requireContext(), "Workout duplicated", Toast.LENGTH_SHORT).show();
                    return true;
                case 4:
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Delete workout?")
                            .setMessage("Remove this workout and its exercise list?")
                            .setPositiveButton("Delete", (d, w) -> {
                                viewModel.deleteTemplate(templateId);
                                Navigation.findNavController(requireView()).navigateUp();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void showRenameDialog() {
        EditText input = new EditText(requireContext());
        if (currentTemplate != null) {
            input.setText(currentTemplate.name);
        }
        input.setTextColor(requireContext().getColor(R.color.text_primary));
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rename Workout")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> viewModel.renameTemplate(templateId, input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showScheduleDialog() {
        Bundle args = new Bundle();
        args.putString("templateId", templateId);
        Navigation.findNavController(requireView()).navigate(R.id.scheduleCalendarFragment, args);
    }

    private void openExercisePicker(@NonNull String mode, @Nullable String replaceTemplateExerciseId) {
        Bundle args = new Bundle();
        args.putString("templateId", templateId);
        args.putString("mode", mode);
        if (replaceTemplateExerciseId != null) {
            args.putString("replaceTemplateExerciseId", replaceTemplateExerciseId);
        }
        Navigation.findNavController(requireView()).navigate(R.id.exercisePickerFragment, args);
    }

    private void openMetadata(@NonNull TemplateExerciseWithDetail item) {
        Bundle args = new Bundle();
        args.putString("templateExerciseId", item.item.id);
        args.putString("exerciseName", item.exerciseName);
        Navigation.findNavController(requireView()).navigate(R.id.exerciseMetadataFragment, args);
    }

    private void openExerciseDetail(@NonNull TemplateExerciseWithDetail item) {
        Bundle args = new Bundle();
        args.putString("exerciseId", item.item.exerciseId);
        Navigation.findNavController(requireView()).navigate(R.id.exerciseDetailFragment, args);
    }

    @Override
    public void onExerciseClick(@NonNull TemplateExerciseWithDetail item) {
        openExerciseDetail(item);
    }

    @Override
    public void onMetadataChipsClick(@NonNull TemplateExerciseWithDetail item) {
        openMetadata(item);
    }

    @Override
    public void onExerciseMoreClick(
            @NonNull View anchor,
            @NonNull TemplateExerciseWithDetail item,
            boolean canGroupWithNext,
            boolean isGroupedWithNext
    ) {
        PopupExerciseActionsBinding popupBinding = PopupExerciseActionsBinding.inflate(
                LayoutInflater.from(requireContext())
        );
        popupBinding.actionGroupWithNext.setVisibility(canGroupWithNext ? View.VISIBLE : View.GONE);
        popupBinding.tvGroupActionLabel.setText(
                isGroupedWithNext ? R.string.ungroup_exercise : R.string.group_with_next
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

        popupBinding.actionReplace.setOnClickListener(v -> {
            popup.dismiss();
            openExercisePicker("replace", item.item.id);
        });
        popupBinding.actionEditMetadata.setOnClickListener(v -> {
            popup.dismiss();
            openMetadata(item);
        });
        popupBinding.actionEditExercise.setOnClickListener(v -> {
            popup.dismiss();
            openExerciseDetail(item);
        });
        popupBinding.actionDuplicate.setOnClickListener(v -> {
            popup.dismiss();
            viewModel.duplicateExercise(item.item.id);
        });
        popupBinding.actionGroupWithNext.setOnClickListener(v -> {
            popup.dismiss();
            viewModel.toggleGroupWithNext(item.item.id);
        });
        popupBinding.actionRemove.setOnClickListener(v -> {
            popup.dismiss();
            viewModel.removeExercise(item.item.id, templateId);
        });

        popup.showAsDropDown(anchor, -380, 0);
    }

    @Override
    public void onStartDrag(@NonNull RecyclerView.ViewHolder holder) {
        itemTouchHelper.startDrag(holder);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
