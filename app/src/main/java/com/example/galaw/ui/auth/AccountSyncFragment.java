package com.example.galaw.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.remote.ApiClient;
import com.example.galaw.data.remote.dto.AuthDtos;
import com.example.galaw.databinding.FragmentAccountSyncBinding;
import com.example.galaw.sync.SyncManager;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.timer.RestTimerService;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;

/**
 * Centralized Account & Sync screen opened from the navigation drawer.
 * Displays connected account email, multi-account switcher / Add Account flow,
 * sync toggle with explicit data/sync permission prompt, and Sign Out.
 */
public class AccountSyncFragment extends Fragment {

    private FragmentAccountSyncBinding binding;
    private TokenStore tokenStore;
    private boolean suppressSwitchListener = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAccountSyncBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tokenStore = new TokenStore(requireContext());

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        binding.btnAddAccount.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putBoolean("addAccount", true);
            Navigation.findNavController(v).navigate(R.id.authFragment, args);
        });

        binding.switchSync.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressSwitchListener) {
                return;
            }
            if (isChecked) {
                // Hold switch OFF until user confirms the data/sync permission prompt.
                setSwitchCheckedSilently(false);
                showSyncPermissionPrompt();
            } else {
                tokenStore.setSyncEnabled(false);
                SyncManager.pauseSyncWork(requireContext());
                refreshUi();
            }
        });

        binding.btnSignOut.setOnClickListener(v -> performSignOut());

        refreshUi();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && tokenStore != null) {
            if (!tokenStore.isSignedIn()) {
                navigateToAuthRoot();
                return;
            }
            refreshUi();
        }
    }

    private void refreshUi() {
        if (binding == null) {
            return;
        }
        if (!tokenStore.isSignedIn()) {
            navigateToAuthRoot();
            return;
        }

        String email = tokenStore.getEmail();
        String activeUserId = tokenStore.getActiveUserId();
        binding.tvAccountEmail.setText(email != null && !email.isEmpty() ? email : "Signed In");
        binding.tvAccountStatus.setText("Connected account");

        renderOtherSavedAccounts(activeUserId);

        boolean syncEnabled = tokenStore.isSyncEnabled();
        boolean syncPaused = tokenStore.isSyncAuthPaused();
        setSwitchCheckedSilently(syncEnabled);

        if (!syncEnabled) {
            binding.tvSyncStatusTitle.setText("Sync Off");
            binding.tvSyncStatusSubtitle.setText(
                    "Your workouts are stored locally on this device. Turn Sync ON to back up and sync across devices."
            );
            binding.tvSyncStatusTitle.setTextColor(requireContext().getColor(R.color.text_primary));
            binding.btnSyncAction.setVisibility(View.GONE);
        } else if (syncPaused) {
            binding.tvSyncStatusTitle.setText("Sync Paused");
            binding.tvSyncStatusSubtitle.setText("Session expired — sign in again to resume sync.");
            binding.tvSyncStatusTitle.setTextColor(requireContext().getColor(R.color.red_soft_text));
            binding.btnSyncAction.setVisibility(View.VISIBLE);
            binding.btnSyncAction.setText("Sign In Again");
            binding.btnSyncAction.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putBoolean("addAccount", true);
                Navigation.findNavController(v).navigate(R.id.authFragment, args);
            });
        } else {
            binding.tvSyncStatusTitle.setText("Auto-Sync Active");
            binding.tvSyncStatusSubtitle.setText("Automatic background sync active");
            binding.tvSyncStatusTitle.setTextColor(requireContext().getColor(R.color.progress_positive));
            binding.btnSyncAction.setVisibility(View.VISIBLE);
            binding.btnSyncAction.setText("Sync Now");
            binding.btnSyncAction.setOnClickListener(v -> {
                SyncManager.triggerSyncNow(requireContext());
                Toast.makeText(requireContext(), "Syncing in background...", Toast.LENGTH_SHORT).show();
            });
        }

        String lastErr = tokenStore.getLastSyncError();
        if (syncEnabled && lastErr != null && !lastErr.isEmpty()) {
            binding.tvSyncError.setVisibility(View.VISIBLE);
            binding.tvSyncError.setText(lastErr);
        } else {
            binding.tvSyncError.setVisibility(View.GONE);
        }
    }

    private void renderOtherSavedAccounts(@NonNull String activeUserId) {
        binding.llOtherAccounts.removeAllViews();
        List<TokenStore.SavedAccount> saved = tokenStore.getSavedAccounts();
        int otherCount = 0;
        for (TokenStore.SavedAccount acc : saved) {
            if (acc.userId == null || acc.userId.equals(activeUserId)) {
                continue;
            }
            otherCount++;
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundResource(R.drawable.bg_input_field);
            int padH = (int) (12 * getResources().getDisplayMetrics().density);
            int padV = (int) (10 * getResources().getDisplayMetrics().density);
            row.setPadding(padH, padV, padH, padV);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.topMargin = (int) (8 * getResources().getDisplayMetrics().density);
            row.setLayoutParams(lp);

            TextView tvEmail = new TextView(requireContext());
            tvEmail.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvEmail.setText(acc.email != null && !acc.email.isEmpty() ? acc.email : acc.userId);
            tvEmail.setTextColor(requireContext().getColor(R.color.text_primary));
            tvEmail.setTextSize(14f);

            TextView tvSwitch = new TextView(requireContext());
            tvSwitch.setText("Switch");
            tvSwitch.setTextColor(requireContext().getColor(R.color.red_soft_text));
            tvSwitch.setTextSize(13f);
            tvSwitch.setTypeface(tvSwitch.getTypeface(), android.graphics.Typeface.BOLD);

            row.addView(tvEmail);
            row.addView(tvSwitch);
            row.setOnClickListener(v -> {
                String outgoingUserId = tokenStore.getActiveUserId();
                if (tokenStore.switchAccount(acc.userId)) {
                    RestTimerService.cancelNotificationAndStop(requireContext());
                    AppDatabase.ioExecutor().execute(() ->
                            AppDatabase.getInstance(requireContext()).restTimerDao().clear(outgoingUserId));
                    tokenStore.setLastSyncError(null);
                    if (tokenStore.isSyncEnabled()) {
                        SyncManager.schedulePeriodicSync(requireContext());
                        SyncManager.triggerSyncNow(requireContext());
                    }
                    Toast.makeText(requireContext(), "Switched to " + acc.email, Toast.LENGTH_SHORT).show();
                    if (getView() != null) {
                        NavController nav = Navigation.findNavController(requireView());
                        NavOptions opts = new NavOptions.Builder()
                                .setLaunchSingleTop(true)
                                .setPopUpTo(nav.getGraph().getId(), true)
                                .build();
                        nav.navigate(R.id.homeFragment, null, opts);
                        nav.navigate(R.id.accountSyncFragment);
                    } else {
                        refreshUi();
                    }
                }
            });
            binding.llOtherAccounts.addView(row);
        }
        binding.llOtherAccounts.setVisibility(otherCount > 0 ? View.VISIBLE : View.GONE);
    }

    private void showSyncPermissionPrompt() {
        String email = tokenStore.getEmail() != null ? tokenStore.getEmail() : "your account";
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Allow Cloud Data Sync?")
                .setMessage("Allow Galaw to upload and sync your workouts, custom exercises, and training logs with "
                        + email + "?\n\nYour data will also remain stored offline on this device.")
                .setPositiveButton("Allow & Sync", (d, w) -> {
                    tokenStore.setSyncEnabled(true);
                    tokenStore.setLastSyncError(null);
                    setSwitchCheckedSilently(true);
                    SyncManager.schedulePeriodicSync(requireContext());
                    SyncManager.triggerSyncNow(requireContext());
                    refreshUi();
                })
                .setNegativeButton("Not Now", (d, w) -> {
                    tokenStore.setSyncEnabled(false);
                    setSwitchCheckedSilently(false);
                    refreshUi();
                })
                .setOnCancelListener(d -> {
                    tokenStore.setSyncEnabled(false);
                    setSwitchCheckedSilently(false);
                    refreshUi();
                })
                .show();
    }

    private void setSwitchCheckedSilently(boolean checked) {
        suppressSwitchListener = true;
        binding.switchSync.setChecked(checked);
        suppressSwitchListener = false;
    }

    private void performSignOut() {
        String outgoingUserId = tokenStore.getActiveUserId();
        String refresh = tokenStore.getRefreshToken();
        String url = tokenStore.getWorkerBaseUrl();
        RestTimerService.cancelNotificationAndStop(requireContext());
        AuthFragment.clearCredentialState(requireContext());
        SyncManager.pauseSyncWork(requireContext());
        tokenStore.clearSession();
        AppDatabase db = AppDatabase.getInstance(requireContext());
        AppDatabase.ioExecutor().execute(() -> db.restTimerDao().clear(outgoingUserId));
        if (refresh != null) {
            AppDatabase.ioExecutor().execute(() -> {
                try {
                    ApiClient.create(url).logout(new AuthDtos.RefreshRequest(refresh)).execute();
                } catch (Exception ignored) {
                }
            });
        }
        navigateToAuthRoot();
    }

    private void navigateToAuthRoot() {
        if (getView() == null) {
            return;
        }
        NavController nav = Navigation.findNavController(requireView());
        NavOptions opts = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(nav.getGraph().getId(), true)
                .build();
        nav.navigate(R.id.authFragment, null, opts);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
