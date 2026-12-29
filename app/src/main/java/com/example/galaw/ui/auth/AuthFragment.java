package com.example.galaw.ui.auth;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.databinding.FragmentAuthBinding;
import com.example.galaw.ui.common.AppErrorDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class AuthFragment extends Fragment {

    private FragmentAuthBinding binding;
    private AuthViewModel viewModel;
    private boolean addAccountMode = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAuthBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        addAccountMode = getArguments() != null && getArguments().getBoolean("addAccount", false);

        boolean signedIn = viewModel.isCurrentlySignedIn();
        binding.btnBack.setVisibility((addAccountMode || signedIn) ? View.VISIBLE : View.GONE);
        if (addAccountMode) {
            binding.tvAuthTitle.setText("Add Account");
            binding.tvAuthSubtitle.setText("Sign in to add or switch to another Galaw account.");
        } else {
            binding.tvAuthTitle.setText("Sign In");
            binding.tvAuthSubtitle.setText("Sign in to access your workouts and train seamlessly offline.");
        }

        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading -> {
            boolean enabled = !Boolean.TRUE.equals(isLoading);
            binding.btnSignIn.setEnabled(enabled);
            binding.btnGoogleSignIn.setEnabled(enabled);
            binding.btnForgotPassword.setEnabled(enabled);
            binding.tvGoToSignUp.setEnabled(enabled);
        });

        viewModel.getStatusMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isEmpty()) {
                binding.tvAuthStatus.setVisibility(View.VISIBLE);
                binding.tvAuthStatus.setText(msg);
            }
        });

        viewModel.getErrorDialogMessage().observe(getViewLifecycleOwner(), err -> {
            if (err != null && !err.isEmpty()) {
                viewModel.clearErrorDialog();
                AppErrorDialog.show(requireContext(), "Sign-In Error", err);
            }
        });

        viewModel.getAuthSuccess().observe(getViewLifecycleOwner(), success -> {
            if (Boolean.TRUE.equals(success) && getView() != null) {
                NavController nav = Navigation.findNavController(requireView());
                NavOptions opts = new NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(nav.getGraph().getId(), true)
                        .build();
                nav.navigate(R.id.homeFragment, null, opts);
                if (addAccountMode) {
                    nav.navigate(R.id.accountSyncFragment);
                }
            }
        });

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnSignIn.setOnClickListener(v -> viewModel.signIn(
                binding.etEmail.getText().toString(),
                binding.etPassword.getText().toString()
        ));
        binding.btnGoogleSignIn.setOnClickListener(v -> {
            if (addAccountMode) {
                GoogleCredentialHelper.clearState(requireContext());
            }
            GoogleCredentialHelper.launch(
                    requireActivity(),
                    requireContext(),
                    idToken -> viewModel.signInWithGoogle(idToken)
            );
        });
        binding.btnForgotPassword.setOnClickListener(v -> showResetDialog());
        binding.tvGoToSignUp.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.signUpFragment));
    }

    private void showResetDialog() {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etCode = new EditText(requireContext());
        etCode.setHint("6-digit reset code");
        etCode.setTextColor(requireContext().getColor(R.color.text_primary));
        etCode.setHintTextColor(requireContext().getColor(R.color.text_muted));
        layout.addView(etCode);

        EditText etNewPassword = new EditText(requireContext());
        etNewPassword.setHint("New password (8+ chars)");
        etNewPassword.setTextColor(requireContext().getColor(R.color.text_primary));
        etNewPassword.setHintTextColor(requireContext().getColor(R.color.text_muted));
        layout.addView(etNewPassword);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Password Reset")
                .setView(layout)
                .setNeutralButton("Send Code", (d, w) -> viewModel.requestResetCode(
                        binding.etEmail.getText().toString()
                ))
                .setPositiveButton("Reset Password", (d, w) -> viewModel.confirmResetPassword(
                        binding.etEmail.getText().toString(),
                        etCode.getText().toString(),
                        etNewPassword.getText().toString()
                ))
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void clearCredentialState(@NonNull Context context) {
        GoogleCredentialHelper.clearState(context);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
