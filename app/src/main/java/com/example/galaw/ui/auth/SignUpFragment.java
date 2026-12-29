package com.example.galaw.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.databinding.FragmentSignUpBinding;
import com.example.galaw.ui.common.AppErrorDialog;

public class SignUpFragment extends Fragment {

    private FragmentSignUpBinding binding;
    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSignUpBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        viewModel.getLoading().observe(getViewLifecycleOwner(), isLoading -> {
            boolean enabled = !Boolean.TRUE.equals(isLoading);
            binding.btnCreateAccount.setEnabled(enabled);
            binding.btnGoogleSignUp.setEnabled(enabled);
            binding.tvGoToSignIn.setEnabled(enabled);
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
                AppErrorDialog.show(requireContext(), "Sign-Up Error", err);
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
            }
        });

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.tvGoToSignIn.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        binding.btnCreateAccount.setOnClickListener(v -> viewModel.register(
                binding.etEmail.getText().toString(),
                binding.etPassword.getText().toString()
        ));

        binding.btnGoogleSignUp.setOnClickListener(v -> GoogleCredentialHelper.launch(
                requireActivity(),
                requireContext(),
                idToken -> viewModel.signUpWithGoogle(idToken)
        ));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
