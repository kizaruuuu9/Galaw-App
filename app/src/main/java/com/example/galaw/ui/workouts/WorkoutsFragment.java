package com.example.galaw.ui.workouts;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.databinding.DialogNewFolderBinding;
import com.example.galaw.databinding.FragmentWorkoutsBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class WorkoutsFragment extends Fragment implements WorkoutsListAdapter.Listener {

    private FragmentWorkoutsBinding binding;
    private WorkoutsViewModel viewModel;
    private WorkoutsListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWorkoutsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(WorkoutsViewModel.class);

        adapter = new WorkoutsListAdapter(this);
        binding.rvWorkouts.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvWorkouts.setAdapter(adapter);

        viewModel.getRows().observe(getViewLifecycleOwner(), listRows -> {
            adapter.submitList(listRows);
            boolean empty = listRows.isEmpty();
            binding.tvEmptyWorkouts.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                binding.tvEmptyWorkouts.setText(viewModel.hasActiveSearchOrFilter()
                        ? R.string.no_matching_workouts_message
                        : R.string.no_workouts_message);
            }
        });

        binding.btnSearch.setOnClickListener(v -> {
            boolean showing = binding.etSearchWorkouts.getVisibility() == View.VISIBLE;
            binding.etSearchWorkouts.setVisibility(showing ? View.GONE : View.VISIBLE);
            if (showing) {
                binding.etSearchWorkouts.setText("");
                viewModel.setSearchQuery("");
            } else {
                binding.etSearchWorkouts.requestFocus();
            }
        });

        binding.etSearchWorkouts.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.btnFilterSparkles.setOnClickListener(v -> {
            boolean editedOnly = viewModel.toggleEditedOnlyFilter();
            Toast.makeText(
                    requireContext(),
                    editedOnly ? "Showing edited workouts" : "Showing all workouts",
                    Toast.LENGTH_SHORT
            ).show();
        });

        binding.btnAddWorkout.setOnClickListener(v -> openNewWorkoutPicker());
        binding.btnAiAssistantFab.setOnClickListener(v -> openAssistant());
        binding.btnAddFolder.setOnClickListener(v -> showFolderDialog(null));

        binding.btnMenu.setOnClickListener(v ->
                com.example.galaw.ui.common.DrawerHost.open(this));
        binding.btnNotifications.setOnClickListener(v ->
                Toast.makeText(requireContext(), "All changes saved locally", Toast.LENGTH_SHORT).show());
        binding.btnQuickHelp.setOnClickListener(v -> openAssistant());
    }

    private void openAssistant() {
        new com.example.galaw.ui.assistant.AssistantBottomSheet()
                .show(getParentFragmentManager(), "galaw_assistant");
    }

    @Override
    public void onToggleFolder(@NonNull WorkoutFolderEntity folder) {
        viewModel.toggleFolderExpanded(folder);
    }

    @Override
    public void onFolderMore(@NonNull View anchor, @NonNull WorkoutFolderEntity folder) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "Rename Folder");
        menu.getMenu().add(0, 2, 1, "Delete Folder");
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                showFolderDialog(folder);
                return true;
            } else if (item.getItemId() == 2) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Delete folder?")
                        .setMessage("This will also remove all workouts inside \"" + folder.name + "\".")
                        .setPositiveButton("Delete", (d, w) -> viewModel.deleteFolder(folder.id))
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            }
            return false;
        });
        menu.show();
    }

    private void openNewWorkoutPicker() {
        Bundle args = new Bundle();
        args.putString("mode", "new_workout");
        Navigation.findNavController(requireView()).navigate(R.id.exercisePickerFragment, args);
    }

    @Override
    public void onOpenWorkout(@NonNull WorkoutTemplateSummary summary) {
        Bundle args = new Bundle();
        args.putString("templateId", summary.template.id);
        Navigation.findNavController(requireView()).navigate(R.id.workoutDetailFragment, args);
    }

    @Override
    public void onStartWorkout(@NonNull WorkoutTemplateSummary summary) {
        com.example.galaw.ui.session.SessionLaunchHelper.launchTemplateWorkout(
                requireActivity(),
                Navigation.findNavController(requireView()),
                summary.template.id,
                summary.template.name
        );
    }

    @Override
    public void onWorkoutMore(@NonNull View anchor, @NonNull WorkoutTemplateSummary summary) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "Open Workout");
        menu.getMenu().add(0, 2, 1, "Rename Workout");
        menu.getMenu().add(0, 3, 2, "Duplicate Workout");
        menu.getMenu().add(0, 4, 3, "Delete Workout");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    onOpenWorkout(summary);
                    return true;
                case 2:
                    showRenameWorkoutDialog(summary);
                    return true;
                case 3:
                    viewModel.duplicateTemplate(summary.template.id);
                    return true;
                case 4:
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Delete workout?")
                            .setMessage("Remove \"" + summary.template.name + "\" from your workouts?")
                            .setPositiveButton("Delete", (d, w) -> viewModel.deleteTemplate(summary.template.id))
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void showFolderDialog(@Nullable WorkoutFolderEntity existingFolder) {
        boolean isRename = existingFolder != null;
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogNewFolderBinding dBinding = DialogNewFolderBinding.inflate(LayoutInflater.from(requireContext()));
        dialog.setContentView(dBinding.getRoot());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        dBinding.tvDialogTitle.setText(isRename ? R.string.rename_folder_title : R.string.new_folder_title);
        dBinding.tvDialogSubtitle.setText(isRename ? R.string.rename_folder_subtitle : R.string.new_folder_subtitle);
        dBinding.btnCreate.setText(isRename ? R.string.action_save : R.string.action_create);
        if (isRename) {
            dBinding.etFolderName.setText(existingFolder.name);
            dBinding.etFolderName.setSelection(existingFolder.name.length());
        }

        dBinding.btnCancel.setOnClickListener(v -> dialog.dismiss());
        dBinding.btnCreate.setOnClickListener(v -> {
            String entered = dBinding.etFolderName.getText() != null
                    ? dBinding.etFolderName.getText().toString().trim()
                    : "";
            if (entered.isEmpty()) {
                Toast.makeText(requireContext(), "Enter a folder name", Toast.LENGTH_SHORT).show();
                dBinding.etFolderName.requestFocus();
                return;
            }
            if (isRename) {
                viewModel.renameFolder(existingFolder.id, entered);
            } else {
                viewModel.createFolder(entered);
            }
            dialog.dismiss();
        });

        dialog.show();
        dBinding.etFolderName.requestFocus();
        dBinding.etFolderName.post(() -> {
            InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(dBinding.etFolderName, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void showRenameWorkoutDialog(@NonNull WorkoutTemplateSummary summary) {
        EditText input = new EditText(requireContext());
        input.setText(summary.template.name);
        input.setTextColor(requireContext().getColor(R.color.text_primary));
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rename Workout")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> viewModel.renameTemplate(summary.template.id, input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
