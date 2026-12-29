package com.example.galaw.sync;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.example.galaw.data.local.StarterDataSeeder;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores JWT access/refresh tokens encrypted via Android Keystore.
 * Never logs token values.
 */
public class TokenStore {

    public static class SavedAccount {
        public String userId;
        public String email;
        public String accessToken;
        public String refreshToken;

        public SavedAccount() {
        }

        public SavedAccount(
                @NonNull String userId,
                @NonNull String email,
                @NonNull String accessToken,
                @NonNull String refreshToken
        ) {
            this.userId = userId;
            this.email = email;
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
    }

    private static final String PREFS_FILE = "galaw_secure_auth";
    private static final String KEY_ACCESS = "access_token";
    private static final String KEY_REFRESH = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_LAST_SYNC_ERROR = "last_sync_error";
    private static final String KEY_SYNC_AUTH_PAUSED = "sync_auth_paused";
    private static final String KEY_SYNC_ENABLED = "sync_enabled";
    private static final String KEY_SAVED_ACCOUNTS = "saved_accounts";
    public static final String DEFAULT_BASE_URL = "https://galaw-worker.flexjunkie066.workers.dev/";

    private static final Gson GSON = new Gson();
    private static final Type ACCOUNT_LIST_TYPE = new TypeToken<List<SavedAccount>>() {}.getType();

    private final SharedPreferences prefs;

    public TokenStore(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences resolved;
        try {
            MasterKey masterKey = new MasterKey.Builder(appContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            resolved = EncryptedSharedPreferences.create(
                    appContext,
                    PREFS_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize EncryptedSharedPreferences", e);
        }
        this.prefs = resolved;
    }

    public void saveSession(
            @NonNull String accessToken,
            @NonNull String refreshToken,
            @NonNull String userId,
            @NonNull String email
    ) {
        List<SavedAccount> accounts = readSavedAccountsRaw();
        String existingActiveId = prefs.getString(KEY_USER_ID, null);
        String existingActiveEmail = prefs.getString(KEY_EMAIL, null);
        String existingAccess = prefs.getString(KEY_ACCESS, null);
        String existingRefresh = prefs.getString(KEY_REFRESH, null);
        if (accounts.isEmpty()
                && existingActiveId != null && !existingActiveId.isEmpty()
                && existingAccess != null && !existingAccess.isEmpty()
                && !existingActiveId.equals(userId)) {
            accounts.add(new SavedAccount(
                    existingActiveId,
                    existingActiveEmail != null ? existingActiveEmail : "",
                    existingAccess,
                    existingRefresh != null ? existingRefresh : ""
            ));
        }
        boolean updated = false;
        for (SavedAccount acc : accounts) {
            if (userId.equals(acc.userId)) {
                acc.email = email;
                acc.accessToken = accessToken;
                acc.refreshToken = refreshToken;
                updated = true;
                break;
            }
        }
        if (!updated) {
            accounts.add(new SavedAccount(userId, email, accessToken, refreshToken));
        }

        prefs.edit()
                .putString(KEY_ACCESS, accessToken)
                .putString(KEY_REFRESH, refreshToken)
                .putString(KEY_USER_ID, userId)
                .putString(KEY_EMAIL, email)
                .putBoolean(KEY_SYNC_AUTH_PAUSED, false)
                .putString(KEY_SAVED_ACCOUNTS, GSON.toJson(accounts))
                .apply();
    }

    public void clearSession() {
        String activeId = prefs.getString(KEY_USER_ID, null);
        List<SavedAccount> accounts = readSavedAccountsRaw();
        if (activeId != null) {
            accounts.removeIf(acc -> activeId.equals(acc.userId));
        }
        prefs.edit()
                .remove(KEY_ACCESS)
                .remove(KEY_REFRESH)
                .remove(KEY_USER_ID)
                .remove(KEY_EMAIL)
                .putBoolean(KEY_SYNC_AUTH_PAUSED, false)
                .putBoolean(KEY_SYNC_ENABLED, false)
                .putString(KEY_SAVED_ACCOUNTS, GSON.toJson(accounts))
                .apply();
    }

    @NonNull
    public List<SavedAccount> getSavedAccounts() {
        List<SavedAccount> accounts = readSavedAccountsRaw();
        String activeId = prefs.getString(KEY_USER_ID, null);
        if (accounts.isEmpty() && isSignedIn() && activeId != null) {
            accounts.add(new SavedAccount(
                    activeId,
                    getEmail() != null ? getEmail() : "",
                    getAccessToken() != null ? getAccessToken() : "",
                    getRefreshToken() != null ? getRefreshToken() : ""
            ));
        }
        return accounts;
    }

    public boolean switchAccount(@NonNull String userId) {
        for (SavedAccount acc : getSavedAccounts()) {
            if (userId.equals(acc.userId) && acc.accessToken != null && !acc.accessToken.isEmpty()) {
                prefs.edit()
                        .putString(KEY_ACCESS, acc.accessToken)
                        .putString(KEY_REFRESH, acc.refreshToken)
                        .putString(KEY_USER_ID, acc.userId)
                        .putString(KEY_EMAIL, acc.email)
                        .putBoolean(KEY_SYNC_AUTH_PAUSED, false)
                        .apply();
                return true;
            }
        }
        return false;
    }

    @NonNull
    private List<SavedAccount> readSavedAccountsRaw() {
        String raw = prefs.getString(KEY_SAVED_ACCOUNTS, null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<SavedAccount> parsed = GSON.fromJson(raw, ACCOUNT_LIST_TYPE);
            return parsed != null ? new ArrayList<>(parsed) : new ArrayList<>();
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    @Nullable
    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS, null);
    }

    @Nullable
    public String getRefreshToken() {
        return prefs.getString(KEY_REFRESH, null);
    }

    @NonNull
    public String getActiveUserId() {
        String id = prefs.getString(KEY_USER_ID, null);
        return (id != null && !id.isEmpty()) ? id : StarterDataSeeder.LOCAL_GUEST_USER_ID;
    }

    @Nullable
    public String getEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    public boolean isSignedIn() {
        String token = getAccessToken();
        String uid = prefs.getString(KEY_USER_ID, null);
        return token != null && !token.isEmpty() && uid != null && !uid.isEmpty();
    }

    @NonNull
    public String getWorkerBaseUrl() {
        return DEFAULT_BASE_URL;
    }

    public void setLastSyncError(@Nullable String sanitizedError) {
        if (sanitizedError == null || sanitizedError.trim().isEmpty()) {
            prefs.edit().remove(KEY_LAST_SYNC_ERROR).apply();
        } else {
            prefs.edit().putString(KEY_LAST_SYNC_ERROR, sanitizedError.trim()).apply();
        }
    }

    @Nullable
    public String getLastSyncError() {
        return prefs.getString(KEY_LAST_SYNC_ERROR, null);
    }

    public void setSyncAuthPaused(boolean paused) {
        prefs.edit().putBoolean(KEY_SYNC_AUTH_PAUSED, paused).apply();
    }

    public boolean isSyncAuthPaused() {
        return prefs.getBoolean(KEY_SYNC_AUTH_PAUSED, false);
    }

    public void setSyncEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SYNC_ENABLED, enabled).apply();
    }

    public boolean isSyncEnabled() {
        return prefs.getBoolean(KEY_SYNC_ENABLED, false);
    }
}
