package com.example.galaw.ui.assistant;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.galaw.R;
import com.example.galaw.databinding.BottomSheetAssistantBinding;
import com.example.galaw.ui.common.AppErrorDialog;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class AssistantBottomSheet extends BottomSheetDialogFragment {

    private static final String[] FAQ_PROMPTS = {
            "How do I log sets & rest timer?",
            "How do +2 progress indicators work?",
            "How do I switch kg / lbs?",
            "How do I schedule workouts?",
            "How is my workout progress trending?"
    };

    private BottomSheetAssistantBinding binding;
    private AssistantViewModel viewModel;
    private AssistantChatAdapter adapter;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return dialog;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            FrameLayout bottomSheet = ((BottomSheetDialog) getDialog())
                    .findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetAssistantBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AssistantViewModel.class);

        adapter = new AssistantChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        binding.rvAssistantMessages.setLayoutManager(lm);
        binding.rvAssistantMessages.setAdapter(adapter);

        populateFaqChips();

        viewModel.getMessages().observe(getViewLifecycleOwner(), list -> {
            if (list != null) {
                adapter.submitList(list);
                if (!list.isEmpty()) {
                    binding.rvAssistantMessages.scrollToPosition(list.size() - 1);
                }
            }
        });

        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading -> {
            boolean busy = Boolean.TRUE.equals(isLoading);
            binding.btnSendAssistant.setEnabled(!busy);
            binding.tvAssistantTyping.setVisibility(busy ? View.VISIBLE : View.GONE);
        });

        viewModel.getErrorEvent().observe(getViewLifecycleOwner(), err -> {
            if (err != null && !err.isEmpty()) {
                viewModel.clearErrorEvent();
                AppErrorDialog.show(requireContext(), "Assistant Notice", err);
            }
        });

        binding.btnCloseAssistant.setOnClickListener(v -> dismiss());
        binding.btnSendAssistant.setOnClickListener(v -> submitInput());
        binding.etAssistantInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitInput();
                return true;
            }
            return false;
        });
    }

    private void populateFaqChips() {
        binding.llFaqChips.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (12 * density);
        int padV = (int) (6 * density);
        int gap = (int) (8 * density);

        for (int i = 0; i < FAQ_PROMPTS.length; i++) {
            final String prompt = FAQ_PROMPTS[i];
            TextView chip = new TextView(requireContext());
            chip.setBackgroundResource(R.drawable.bg_chip_neutral);
            chip.setPadding(padH, padV, padH, padV);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            chip.setTextSize(12f);
            chip.setText(prompt);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < FAQ_PROMPTS.length - 1) {
                lp.setMarginEnd(gap);
            }
            chip.setOnClickListener(v -> viewModel.sendQuestion(prompt));
            binding.llFaqChips.addView(chip, lp);
        }
    }

    private void submitInput() {
        String text = binding.etAssistantInput.getText() != null
                ? binding.etAssistantInput.getText().toString().trim()
                : "";
        if (!text.isEmpty()) {
            binding.etAssistantInput.setText("");
            viewModel.sendQuestion(text);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
