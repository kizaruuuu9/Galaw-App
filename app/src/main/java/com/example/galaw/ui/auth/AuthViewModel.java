package com.example.galaw.ui.auth;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.common.ErrorSanitizer;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.remote.ApiClient;
import com.example.galaw.data.remote.GalawApiService;
import com.example.galaw.data.remote.dto.AuthDtos;
import com.example.galaw.sync.ClientKeyDeriver;
import com.example.galaw.sync.RoomLocalSyncStore;
import com.example.galaw.sync.SyncManager;
import com.example.galaw.sync.TokenStore;
import retrofit2.Response;

public class AuthViewModel extends AndroidViewModel {

    private final TokenStore tokenStore;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> statusMessage = new MutableLiveData<>();
    private final MutableLiveData<String> errorDialogMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> authSuccess = new MutableLiveData<>(false);

    public AuthViewModel(@NonNull Application application) {
        super(application);
        tokenStore = new TokenStore(application);
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getStatusMessage() {
        return statusMessage;
    }

    public LiveData<String> getErrorDialogMessage() {
        return errorDialogMessage;
    }

    public void clearErrorDialog() {
        errorDialogMessage.setValue(null);
    }

    public LiveData<Boolean> getAuthSuccess() {
        return authSuccess;
    }

    public boolean isCurrentlySignedIn() {
        return tokenStore.isSignedIn();
    }

    public void signIn(@NonNull String email, @NonNull String password) {
        authenticate(email, password, false);
    }

    public void register(@NonNull String email, @NonNull String password) {
        authenticate(email, password, true);
    }

    public void signInWithGoogle(@NonNull String idToken) {
        authenticateWithGoogle(idToken, "login");
    }

    public void signUpWithGoogle(@NonNull String idToken) {
        authenticateWithGoogle(idToken, "register");
    }

    private void authenticateWithGoogle(@NonNull String idToken, @NonNull String mode) {
        loading.setValue(true);
        AppDatabase.ioExecutor().execute(() -> {
            try {
                GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
                Response<AuthDtos.AuthResponse> res = api.googleAuth(
                        new AuthDtos.GoogleAuthRequest(idToken, mode)
                ).execute();
                if (res.isSuccessful() && res.body() != null && res.body().accessToken != null) {
                    completeLogin(res.body());
                } else {
                    String errBody = readErrorBody(res);
                    errorDialogMessage.postValue(ErrorSanitizer.fromHttpError(res.code(), errBody));
                }
            } catch (Exception e) {
                errorDialogMessage.postValue(ErrorSanitizer.fromThrowable(e));
            } finally {
                loading.postValue(false);
            }
        });
    }

    public void requestResetCode(@NonNull String email) {
        if (!email.contains("@")) {
            statusMessage.setValue("Enter a valid email address.");
            return;
        }
        loading.setValue(true);
        AppDatabase.ioExecutor().execute(() -> {
            try {
                GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
                Response<AuthDtos.OkResponse> res = api.forgotPassword(
                        new AuthDtos.ForgotPasswordRequest(email.trim())
                ).execute();
                if (res.isSuccessful()) {
                    statusMessage.postValue("If the account exists, a 6-digit reset code was sent to your email.");
                } else {
                    errorDialogMessage.postValue(ErrorSanitizer.fromHttpError(res.code(), readErrorBody(res)));
                }
            } catch (Exception e) {
                errorDialogMessage.postValue(ErrorSanitizer.fromThrowable(e));
            } finally {
                loading.postValue(false);
            }
        });
    }

    public void confirmResetPassword(
            @NonNull String email,
            @NonNull String code,
            @NonNull String newPassword
    ) {
        if (newPassword.length() < 8 || code.trim().length() != 6) {
            statusMessage.setValue("Enter the 6-digit code and an 8+ character password.");
            return;
        }
        loading.setValue(true);
        AppDatabase.ioExecutor().execute(() -> {
            try {
                String clientKey = ClientKeyDeriver.deriveClientKey(email, newPassword);
                GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
                Response<AuthDtos.OkResponse> res = api.resetPassword(
                        new AuthDtos.ResetPasswordRequest(email.trim(), code.trim(), clientKey)
                ).execute();
                if (res.isSuccessful()) {
                    statusMessage.postValue("Password updated. You can sign in now.");
                } else {
                    errorDialogMessage.postValue(ErrorSanitizer.fromHttpError(res.code(), readErrorBody(res)));
                }
            } catch (Exception e) {
                errorDialogMessage.postValue(ErrorSanitizer.fromThrowable(e));
            } finally {
                loading.postValue(false);
            }
        });
    }

    private void authenticate(
            @NonNull String email,
            @NonNull String password,
            boolean isRegister
    ) {
        String trimmedEmail = email.trim();
        if (!trimmedEmail.contains("@") || password.length() < 8) {
            statusMessage.setValue("Enter a valid email and an 8+ character password.");
            return;
        }
        loading.setValue(true);

        AppDatabase.ioExecutor().execute(() -> {
            try {
                String clientKey = ClientKeyDeriver.deriveClientKey(trimmedEmail, password);
                GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
                AuthDtos.AuthRequest req = new AuthDtos.AuthRequest(trimmedEmail, clientKey);
                Response<AuthDtos.AuthResponse> res = isRegister
                        ? api.register(req).execute()
                        : api.login(req).execute();

                if (res.isSuccessful() && res.body() != null && res.body().accessToken != null) {
                    completeLogin(res.body());
                } else {
                    errorDialogMessage.postValue(ErrorSanitizer.fromHttpError(res.code(), readErrorBody(res)));
                }
            } catch (Exception e) {
                errorDialogMessage.postValue(ErrorSanitizer.fromThrowable(e));
            } finally {
                loading.postValue(false);
            }
        });
    }

    private void completeLogin(@NonNull AuthDtos.AuthResponse body) {
        tokenStore.saveSession(body.accessToken, body.refreshToken, body.userId, body.email);
        tokenStore.setLastSyncError(null);
        AppDatabase db = AppDatabase.getInstance(getApplication());
        RoomLocalSyncStore.migrateGuestDataToUser(
                db,
                StarterDataSeeder.LOCAL_GUEST_USER_ID,
                body.userId
        );
        StarterDataSeeder.seedTemplatesForUser(db, body.userId);
        SyncManager.schedulePeriodicSync(getApplication());
        SyncManager.triggerSyncNow(getApplication());
        authSuccess.postValue(true);
    }

    @Nullable
    private static String readErrorBody(@NonNull Response<?> res) {
        try {
            if (res.errorBody() != null) {
                return res.errorBody().string();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
