package com.example.galaw.sync;

import androidx.annotation.NonNull;
import com.example.galaw.data.remote.dto.SyncDtos;
import java.io.IOException;
import java.util.List;

/**
 * Pure two-way delta sync engine (push dirty rows, pull since cursor with LWW merge).
 * Decoupled from Android framework so conflict-resolution rules are testable on JVM.
 */
public class SyncEngine {

    public interface LocalSyncStore {
        @NonNull
        SyncDtos.PushRequest collectDirty(@NonNull String userId);

        void markAcceptedSynced(@NonNull String userId, @NonNull List<String> acceptedIds);

        long getPullCursorMs(@NonNull String userId);

        void applyPulledAndAdvanceCursor(
                @NonNull String userId,
                @NonNull SyncDtos.PullResponse response,
                long syncedAtMs
        );
    }

    public interface RemoteSyncGateway {
        @NonNull
        SyncDtos.PushResponse push(@NonNull String accessToken, @NonNull SyncDtos.PushRequest request)
                throws IOException, UnauthorizedException, ForbiddenException;

        @NonNull
        SyncDtos.PullResponse pull(@NonNull String accessToken, long sinceMs)
                throws IOException, UnauthorizedException, ForbiddenException;
    }

    public static class UnauthorizedException extends Exception {
        public UnauthorizedException(String message) {
            super(message);
        }
    }

    public static class ForbiddenException extends Exception {
        public ForbiddenException(String message) {
            super(message);
        }
    }

    public static class SyncResult {
        public final int pushedCount;
        public final int pulledCount;
        public final long cursorMs;

        public SyncResult(int pushedCount, int pulledCount, long cursorMs) {
            this.pushedCount = pushedCount;
            this.pulledCount = pulledCount;
            this.cursorMs = cursorMs;
        }
    }

    private final LocalSyncStore localStore;
    private final RemoteSyncGateway remoteGateway;

    public SyncEngine(@NonNull LocalSyncStore localStore, @NonNull RemoteSyncGateway remoteGateway) {
        this.localStore = localStore;
        this.remoteGateway = remoteGateway;
    }

    @NonNull
    public SyncResult sync(@NonNull String userId, @NonNull String accessToken)
            throws IOException, UnauthorizedException, ForbiddenException {
        SyncDtos.PushRequest dirty = localStore.collectDirty(userId);
        int pushed = 0;
        if (hasAnyRows(dirty)) {
            SyncDtos.PushResponse pushRes = remoteGateway.push(accessToken, dirty);
            if (pushRes.acceptedIds != null && !pushRes.acceptedIds.isEmpty()) {
                localStore.markAcceptedSynced(userId, pushRes.acceptedIds);
                pushed = pushRes.acceptedIds.size();
            }
        }

        long since = localStore.getPullCursorMs(userId);
        SyncDtos.PullResponse pullRes = remoteGateway.pull(accessToken, since);
        long now = System.currentTimeMillis();
        localStore.applyPulledAndAdvanceCursor(userId, pullRes, now);

        int pulled = (pullRes.exercises != null ? pullRes.exercises.size() : 0)
                + (pullRes.workoutFolders != null ? pullRes.workoutFolders.size() : 0)
                + (pullRes.workoutTemplates != null ? pullRes.workoutTemplates.size() : 0)
                + (pullRes.templateExercises != null ? pullRes.templateExercises.size() : 0)
                + (pullRes.workoutSessions != null ? pullRes.workoutSessions.size() : 0)
                + (pullRes.loggedSets != null ? pullRes.loggedSets.size() : 0);

        return new SyncResult(pushed, pulled, Math.max(since, pullRes.cursorMs));
    }

    private static boolean hasAnyRows(SyncDtos.PushRequest req) {
        return !req.exercises.isEmpty()
                || !req.workoutFolders.isEmpty()
                || !req.workoutTemplates.isEmpty()
                || !req.templateExercises.isEmpty()
                || !req.workoutSessions.isEmpty()
                || !req.loggedSets.isEmpty();
    }
}
