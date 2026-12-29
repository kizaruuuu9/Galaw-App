package com.example.galaw.ui.auth;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;
import com.example.galaw.R;
import com.example.galaw.common.ErrorSanitizer;
import com.example.galaw.ui.common.AppErrorDialog;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

/**
 * Shared Credential Manager helper for explicit Google Sign-In / Sign-Up flows.
 */
public final class GoogleCredentialHelper {

    public interface TokenCallback {
        void onIdTokenReceived(@NonNull String idToken);
    }

    private GoogleCredentialHelper() {
    }

    public static void launch(
            @NonNull Activity activity,
            @NonNull Context context,
            @NonNull TokenCallback callback
    ) {
        String webClientId = context.getString(R.string.google_web_client_id).trim();
        if (webClientId.isEmpty()) {
            AppErrorDialog.show(
                    context,
                    "Google Auth Setup Needed",
                    "Google Web Client ID is not configured."
            );
            return;
        }
        CredentialManager credentialManager = CredentialManager.create(context);
        GetSignInWithGoogleOption signInWithGoogleOption =
                new GetSignInWithGoogleOption.Builder(webClientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build();

        credentialManager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(@NonNull GetCredentialResponse result) {
                        handleResult(context, result, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            return;
                        }
                        if (e instanceof NoCredentialException) {
                            launchBottomSheetFallback(activity, context, credentialManager, webClientId, callback);
                            return;
                        }
                        AppErrorDialog.show(
                                context,
                                "Google Auth Error",
                                ErrorSanitizer.sanitize(e.getType() + ": " + e.getMessage())
                        );
                    }
                }
        );
    }

    private static void launchBottomSheetFallback(
            @NonNull Activity activity,
            @NonNull Context context,
            @NonNull CredentialManager credentialManager,
            @NonNull String webClientId,
            @NonNull TokenCallback callback
    ) {
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build();
        GetCredentialRequest fallbackRequest = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                activity,
                fallbackRequest,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(@NonNull GetCredentialResponse result) {
                        handleResult(context, result, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            return;
                        }
                        String msg = e.getMessage() != null ? e.getMessage() : "No Google account available";
                        AppErrorDialog.show(
                                context,
                                "Google Auth Error",
                                ErrorSanitizer.sanitize(e.getType() + ": " + msg)
                        );
                    }
                }
        );
    }

    private static void handleResult(
            @NonNull Context context,
            @NonNull GetCredentialResponse result,
            @NonNull TokenCallback callback
    ) {
        Credential credential = result.getCredential();
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleCred = GoogleIdTokenCredential.createFrom(credential.getData());
                callback.onIdTokenReceived(googleCred.getIdToken());
            } catch (Exception e) {
                AppErrorDialog.show(context, "Google Auth Error", ErrorSanitizer.fromThrowable(e));
            }
        } else {
            AppErrorDialog.show(context, "Google Auth Error", "Unexpected credential type returned.");
        }
    }

    public static void clearState(@NonNull Context context) {
        try {
            CredentialManager.create(context).clearCredentialStateAsync(
                    new ClearCredentialStateRequest(),
                    new CancellationSignal(),
                    ContextCompat.getMainExecutor(context),
                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override
                        public void onResult(Void result) {}

                        @Override
                        public void onError(@NonNull ClearCredentialException e) {}
                    }
            );
        } catch (Exception ignored) {
        }
    }
}
