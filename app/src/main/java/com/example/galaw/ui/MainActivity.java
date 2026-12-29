package com.example.galaw.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import com.example.galaw.R;
import com.example.galaw.data.local.ExerciseLibrarySeeder;
import com.example.galaw.databinding.ActivityMainBinding;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.ui.common.DrawerHost;

public class MainActivity extends AppCompatActivity implements DrawerHost {

    public static final String EXTRA_OPEN_SESSION_ID = "com.example.galaw.EXTRA_OPEN_SESSION_ID";

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(false);
        insetsController.setAppearanceLightNavigationBars(false);

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            binding.bottomNavigation.setPadding(0, 0, 0, systemBars.bottom);
            return insets;
        });

        ExerciseLibrarySeeder.seedInBackground(this);

        MainViewModel viewModel = new ViewModelProvider(this).get(MainViewModel.class);
        viewModel.getActiveUserId().observe(this, userId -> {
            // Active user ID is scoped for Room repositories and future sync.
        });

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                TokenStore store = new TokenStore(this);
                boolean signedIn = store.isSignedIn();
                int id = destination.getId();
                if (!signedIn && id != R.id.authFragment && id != R.id.signUpFragment) {
                    NavOptions authOpts = new NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setPopUpTo(controller.getGraph().getId(), true)
                            .build();
                    controller.navigate(R.id.authFragment, null, authOpts);
                    return;
                }
                boolean isMainDestination = id == R.id.homeFragment
                        || id == R.id.statsFragment
                        || id == R.id.workoutsFragment
                        || id == R.id.libraryFragment;
                binding.drawerLayout.setDrawerLockMode(
                        (signedIn && isMainDestination)
                                ? DrawerLayout.LOCK_MODE_UNLOCKED
                                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                );
                boolean showBottomNav = signedIn && isMainDestination;
                binding.bottomNavigation.setVisibility(showBottomNav ? View.VISIBLE : View.GONE);
                binding.bottomNavDivider.setVisibility(showBottomNav ? View.VISIBLE : View.GONE);
                binding.drawerNavView.setCheckedItem(id);
            });
            enforceAuthGateOnLaunch();
        }

        setupDrawer();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    binding.drawerLayout.closeDrawer(GravityCompat.START);
                } else if (navController != null && navController.popBackStack()) {
                    // Handled by NavController
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });

        handleSessionDeepLink(getIntent());
    }

    private boolean promptedReauthInForeground = false;

    @Override
    protected void onStart() {
        super.onStart();
        TokenStore store = new TokenStore(this);
        if (store.isSignedIn() && store.isSyncEnabled()) {
            if (!store.isSyncAuthPaused()) {
                promptedReauthInForeground = false;
                com.example.galaw.sync.SyncManager.schedulePeriodicSync(this);
                com.example.galaw.sync.SyncManager.triggerSyncNow(this);
            } else if (!promptedReauthInForeground && navController != null) {
                NavDestination current = navController.getCurrentDestination();
                int id = current != null ? current.getId() : 0;
                if (id != R.id.authFragment && id != R.id.signUpFragment) {
                    promptedReauthInForeground = true;
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                            .setTitle("Re-authentication needed")
                            .setMessage("Your account session expired. Your offline workouts are safely saved on this device, but sync is paused until you sign in again.")
                            .setPositiveButton("Sign In", (d, w) -> {
                                Bundle args = new Bundle();
                                args.putBoolean("addAccount", true);
                                navController.navigate(R.id.authFragment, args);
                            })
                            .setNegativeButton("Stay Offline", null)
                            .show();
                }
            }
        }
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleSessionDeepLink(intent);
    }

    private void enforceAuthGateOnLaunch() {
        if (navController == null) {
            return;
        }
        TokenStore store = new TokenStore(this);
        if (!store.isSignedIn()) {
            binding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
            binding.bottomNavigation.setVisibility(View.GONE);
            binding.bottomNavDivider.setVisibility(View.GONE);
            NavDestination current = navController.getCurrentDestination();
            if (current == null || current.getId() != R.id.authFragment) {
                NavOptions opts = new NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(navController.getGraph().getId(), true)
                        .build();
                navController.navigate(R.id.authFragment, null, opts);
            }
        } else {
            binding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        }
    }

    private void updateDrawerHeaderSubtitle() {
        View header = binding.drawerNavView.getHeaderView(0);
        if (header != null) {
            TextView subtitle = header.findViewById(R.id.tv_drawer_subtitle);
            if (subtitle != null) {
                TokenStore store = new TokenStore(this);
                subtitle.setText(store.isSignedIn() && store.getEmail() != null
                        ? store.getEmail()
                        : "Account required");
            }
        }
    }

    private void setupDrawer() {
        updateDrawerHeaderSubtitle();

        binding.drawerNavView.setNavigationItemSelectedListener(item -> {
            binding.drawerLayout.closeDrawer(GravityCompat.START);
            if (navController == null) {
                return false;
            }
            int destId = item.getItemId();
            NavDestination current = navController.getCurrentDestination();
            if (current != null && current.getId() == destId) {
                return true;
            }
            if (destId == R.id.homeFragment
                    || destId == R.id.workoutsFragment
                    || destId == R.id.statsFragment
                    || destId == R.id.libraryFragment) {
                NavOptions options = new NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(navController.getGraph().getStartDestinationId(), false)
                        .build();
                navController.navigate(destId, null, options);
            } else {
                navController.navigate(destId);
            }
            return true;
        });
    }

    private void handleSessionDeepLink(Intent intent) {
        if (intent == null || navController == null) {
            return;
        }
        if (!new TokenStore(this).isSignedIn()) {
            enforceAuthGateOnLaunch();
            return;
        }
        String sessionId = intent.getStringExtra(EXTRA_OPEN_SESSION_ID);
        if (sessionId == null || sessionId.isEmpty()) {
            return;
        }
        intent.removeExtra(EXTRA_OPEN_SESSION_ID);

        NavDestination current = navController.getCurrentDestination();
        if (current != null && current.getId() == R.id.activeWorkoutFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putString("sessionId", sessionId);
        navController.navigate(R.id.activeWorkoutFragment, args);
    }

    @Override
    public void openNavigationDrawer() {
        updateDrawerHeaderSubtitle();
        binding.drawerLayout.openDrawer(GravityCompat.START);
    }
}
