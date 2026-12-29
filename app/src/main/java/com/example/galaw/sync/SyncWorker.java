package com.example.galaw.sync;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.example.galaw.common.ErrorSanitizer;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.remote.ApiClient;
import com.example.galaw.data.remote.GalawApiService;
import com.example.galaw.data.remote.dto.AuthDtos;
import com.example.galaw.data.remote.dto.SyncDtos;
import java.io.IOException;
import retrofit2.Response;

public class SyncWorker extends Worker {

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        TokenStore tokenStore = new TokenStore(getApplicationContext());
        if (!tokenStore.isSignedIn() || !tokenStore.isSyncEnabled() || tokenStore.isSyncAuthPaused()) {
            return Result.success();
        }
        String userId = tokenStore.getActiveUserId();
        String accessToken = tokenStore.getAccessToken();
        if (accessToken == null) {
            return Result.success();
        }

        GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
        SyncEngine engine = new SyncEngine(
                new RoomLocalSyncStore(getApplicationContext(), AppDatabase.getInstance(getApplicationContext())),
                new RetrofitGateway(api)
        );

        try {
            engine.sync(userId, accessToken);
            tokenStore.setLastSyncError(null);
            tokenStore.setSyncAuthPaused(false);
            return Result.success();
        } catch (SyncEngine.ForbiddenException e) {
            tokenStore.setSyncAuthPaused(true);
            tokenStore.setLastSyncError("Account permission verification failed. Please sign in again.");
            SyncManager.pauseSyncWork(getApplicationContext());
            return Result.failure();
        } catch (SyncEngine.UnauthorizedException e) {
            String refreshed = tryRefreshToken(api, tokenStore);
            if (refreshed == null) {
                return Result.failure();
            }
            try {
                engine.sync(userId, refreshed);
                tokenStore.setLastSyncError(null);
                tokenStore.setSyncAuthPaused(false);
                return Result.success();
            } catch (SyncEngine.ForbiddenException | SyncEngine.UnauthorizedException authEx) {
                tokenStore.setSyncAuthPaused(true);
                tokenStore.setLastSyncError("Session expired. Please sign in again to resume sync.");
                SyncManager.pauseSyncWork(getApplicationContext());
                return Result.failure();
            } catch (Exception retryEx) {
                tokenStore.setLastSyncError(ErrorSanitizer.fromThrowable(retryEx));
                return Result.retry();
            }
        } catch (IOException e) {
            tokenStore.setLastSyncError(ErrorSanitizer.fromThrowable(e));
            return Result.retry();
        }
    }

    private String tryRefreshToken(GalawApiService api, TokenStore tokenStore) {
        String refresh = tokenStore.getRefreshToken();
        if (refresh == null || refresh.isEmpty()) {
            tokenStore.setSyncAuthPaused(true);
            tokenStore.setLastSyncError("Session expired. Please sign in again to resume sync.");
            SyncManager.pauseSyncWork(getApplicationContext());
            return null;
        }
        try {
            Response<AuthDtos.AuthResponse> res = api.refresh(new AuthDtos.RefreshRequest(refresh)).execute();
            if (res.isSuccessful() && res.body() != null && res.body().accessToken != null) {
                AuthDtos.AuthResponse body = res.body();
                tokenStore.saveSession(body.accessToken, body.refreshToken, body.userId, body.email);
                return body.accessToken;
            }
            tokenStore.setSyncAuthPaused(true);
            tokenStore.setLastSyncError("Session expired. Please sign in again to resume sync.");
            SyncManager.pauseSyncWork(getApplicationContext());
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    private static class RetrofitGateway implements SyncEngine.RemoteSyncGateway {
        private final GalawApiService api;

        RetrofitGateway(GalawApiService api) {
            this.api = api;
        }

        @NonNull
        @Override
        public SyncDtos.PushResponse push(@NonNull String accessToken, @NonNull SyncDtos.PushRequest request)
                throws IOException, SyncEngine.UnauthorizedException, SyncEngine.ForbiddenException {
            Response<SyncDtos.PushResponse> res = api.push("Bearer " + accessToken, request).execute();
            if (res.code() == 401) {
                throw new SyncEngine.UnauthorizedException("401 push");
            }
            if (res.code() == 403) {
                throw new SyncEngine.ForbiddenException("403 push");
            }
            if (!res.isSuccessful() || res.body() == null) {
                throw new IOException("Push failed: HTTP " + res.code());
            }
            return res.body();
        }

        @NonNull
        @Override
        public SyncDtos.PullResponse pull(@NonNull String accessToken, long sinceMs)
                throws IOException, SyncEngine.UnauthorizedException, SyncEngine.ForbiddenException {
            Response<SyncDtos.PullResponse> res = api.pull("Bearer " + accessToken, sinceMs).execute();
            if (res.code() == 401) {
                throw new SyncEngine.UnauthorizedException("401 pull");
            }
            if (res.code() == 403) {
                throw new SyncEngine.ForbiddenException("403 pull");
            }
            if (!res.isSuccessful() || res.body() == null) {
                throw new IOException("Pull failed: HTTP " + res.code());
            }
            return res.body();
        }
    }
}
