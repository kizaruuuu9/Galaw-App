package com.example.galaw.sync;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks hard-deleted local session and set IDs per user until the remote server
 * acknowledges their deletion during sync. Avoids leaving ghost deleted rows in Room.
 */
public final class PendingRemoteDeletesStore {

    private static final String PREFS_NAME = "galaw_pending_remote_deletes";
    private static final String PREFIX_SESSION = "session:";
    private static final String PREFIX_SET = "set:";

    private final SharedPreferences prefs;

    public PendingRemoteDeletesStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void recordDeletedSession(
            @NonNull String userId,
            @NonNull String sessionId,
            long updatedAtMs,
            @NonNull List<String> setIds
    ) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putLong(key(userId, PREFIX_SESSION, sessionId), updatedAtMs);
        for (String setId : setIds) {
            if (setId != null && !setId.isEmpty()) {
                editor.putLong(key(userId, PREFIX_SET, setId), updatedAtMs);
            }
        }
        editor.apply();
    }

    public void recordDeletedSet(@NonNull String userId, @NonNull String setId, long updatedAtMs) {
        prefs.edit().putLong(key(userId, PREFIX_SET, setId), updatedAtMs).apply();
    }

    @NonNull
    public Map<String, Long> getPendingDeletedSessions(@NonNull String userId) {
        return readByPrefix(userId, PREFIX_SESSION);
    }

    @NonNull
    public Map<String, Long> getPendingDeletedSets(@NonNull String userId) {
        return readByPrefix(userId, PREFIX_SET);
    }

    public void markAccepted(@NonNull String userId, @NonNull List<String> acceptedIds) {
        if (acceptedIds.isEmpty()) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit();
        for (String id : acceptedIds) {
            editor.remove(key(userId, PREFIX_SESSION, id));
            editor.remove(key(userId, PREFIX_SET, id));
        }
        editor.apply();
    }

    @NonNull
    private Map<String, Long> readByPrefix(@NonNull String userId, @NonNull String typePrefix) {
        String fullPrefix = userId + "|" + typePrefix;
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            String k = entry.getKey();
            if (k != null && k.startsWith(fullPrefix) && entry.getValue() instanceof Long) {
                result.put(k.substring(fullPrefix.length()), (Long) entry.getValue());
            }
        }
        return result;
    }

    @NonNull
    private static String key(@NonNull String userId, @NonNull String typePrefix, @NonNull String id) {
        return userId + "|" + typePrefix + id;
    }
}
