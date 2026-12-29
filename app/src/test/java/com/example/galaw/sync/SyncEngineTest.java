package com.example.galaw.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import com.example.galaw.data.remote.dto.SyncDtos;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Verifies offline two-device edits, delete-vs-edit conflicts, repeated push idempotency,
 * and cross-user isolation in SyncEngine.
 */
public class SyncEngineTest {

    private static class FakeLocalStore implements SyncEngine.LocalSyncStore {
        final Map<String, Map<String, SyncDtos.FolderDto>> foldersByUser = new HashMap<>();
        final Map<String, Boolean> dirtyFlags = new HashMap<>();
        final Map<String, Long> cursors = new HashMap<>();

        void putLocal(String userId, SyncDtos.FolderDto dto, boolean dirty) {
            foldersByUser.computeIfAbsent(userId, k -> new LinkedHashMap<>()).put(dto.id, dto);
            dirtyFlags.put(userId + ":" + dto.id, dirty);
        }

        @NonNull
        @Override
        public SyncDtos.PushRequest collectDirty(@NonNull String userId) {
            SyncDtos.PushRequest req = new SyncDtos.PushRequest();
            Map<String, SyncDtos.FolderDto> map = foldersByUser.getOrDefault(userId, new HashMap<>());
            for (SyncDtos.FolderDto dto : map.values()) {
                if (Boolean.TRUE.equals(dirtyFlags.get(userId + ":" + dto.id))) {
                    req.workoutFolders.add(dto);
                }
            }
            return req;
        }

        @Override
        public void markAcceptedSynced(@NonNull String userId, @NonNull List<String> acceptedIds) {
            for (String id : acceptedIds) {
                dirtyFlags.put(userId + ":" + id, false);
            }
        }

        @Override
        public long getPullCursorMs(@NonNull String userId) {
            return cursors.getOrDefault(userId, 0L);
        }

        @Override
        public void applyPulledAndAdvanceCursor(
                @NonNull String userId,
                @NonNull SyncDtos.PullResponse response,
                long syncedAtMs
        ) {
            Map<String, SyncDtos.FolderDto> map = foldersByUser.computeIfAbsent(userId, k -> new LinkedHashMap<>());
            for (SyncDtos.FolderDto remote : response.workoutFolders) {
                SyncDtos.FolderDto local = map.get(remote.id);
                long localTs = local != null ? local.updated_at_ms : -1L;
                if (RoomLocalSyncStore.shouldApplyRemote(localTs, remote.updated_at_ms, remote.is_deleted)) {
                    map.put(remote.id, remote);
                    dirtyFlags.put(userId + ":" + remote.id, false);
                }
            }
            cursors.put(userId, Math.max(getPullCursorMs(userId), response.cursorMs));
        }
    }

    private static class FakeRemoteServer implements SyncEngine.RemoteSyncGateway {
        final Map<String, SyncDtos.FolderDto> folders = new LinkedHashMap<>();

        @NonNull
        @Override
        public SyncDtos.PushResponse push(@NonNull String accessToken, @NonNull SyncDtos.PushRequest request) {
            String authUser = accessToken.replace("token_", "");
            SyncDtos.PushResponse res = new SyncDtos.PushResponse();
            for (SyncDtos.FolderDto dto : request.workoutFolders) {
                SyncDtos.FolderDto existing = folders.get(dto.id);
                if (existing != null && !authUser.equals(existing.user_id)) {
                    res.rejectedIds.add(dto.id);
                    continue;
                }
                if (existing == null || RoomLocalSyncStore.shouldApplyRemote(
                        existing.updated_at_ms, dto.updated_at_ms, dto.is_deleted
                )) {
                    SyncDtos.FolderDto copy = copyFolder(dto, authUser);
                    folders.put(copy.id, copy);
                }
                res.acceptedIds.add(dto.id);
            }
            return res;
        }

        @NonNull
        @Override
        public SyncDtos.PullResponse pull(@NonNull String accessToken, long sinceMs) {
            String authUser = accessToken.replace("token_", "");
            SyncDtos.PullResponse res = new SyncDtos.PullResponse();
            long max = sinceMs;
            for (SyncDtos.FolderDto dto : folders.values()) {
                if (authUser.equals(dto.user_id) && dto.updated_at_ms > sinceMs) {
                    res.workoutFolders.add(copyFolder(dto, authUser));
                    if (dto.updated_at_ms > max) {
                        max = dto.updated_at_ms;
                    }
                }
            }
            res.cursorMs = max;
            return res;
        }

        private static SyncDtos.FolderDto copyFolder(SyncDtos.FolderDto src, String userId) {
            SyncDtos.FolderDto c = new SyncDtos.FolderDto();
            c.id = src.id;
            c.user_id = userId;
            c.name = src.name;
            c.sort_order = src.sort_order;
            c.is_expanded = src.is_expanded;
            c.created_at_ms = src.created_at_ms;
            c.updated_at_ms = src.updated_at_ms;
            c.is_deleted = src.is_deleted;
            return c;
        }
    }

    private static SyncDtos.FolderDto folder(String id, String name, long updatedAtMs, int deleted) {
        SyncDtos.FolderDto f = new SyncDtos.FolderDto();
        f.id = id;
        f.name = name;
        f.created_at_ms = 1000L;
        f.updated_at_ms = updatedAtMs;
        f.is_deleted = deleted;
        return f;
    }

    @Test
    public void offlineEditsOnTwoDevicesAndRepeatedPushConvergeViaLww() throws Exception {
        FakeRemoteServer server = new FakeRemoteServer();
        FakeLocalStore device1 = new FakeLocalStore();
        FakeLocalStore device2 = new FakeLocalStore();
        SyncEngine engine1 = new SyncEngine(device1, server);
        SyncEngine engine2 = new SyncEngine(device2, server);

        device1.putLocal("userA", folder("f1", "Upper v1", 2000L, 0), true);
        device2.putLocal("userA", folder("f1", "Upper v2", 3000L, 0), true);

        engine1.sync("userA", "token_userA");
        engine2.sync("userA", "token_userA"); // pushes v2 (3000)
        engine1.sync("userA", "token_userA"); // pulls v2 (3000)

        assertEquals("Upper v2", device1.foldersByUser.get("userA").get("f1").name);
        assertEquals("Upper v2", device2.foldersByUser.get("userA").get("f1").name);

        // Repeated push does nothing and keeps data intact
        SyncEngine.SyncResult repeat = engine1.sync("userA", "token_userA");
        assertEquals(0, repeat.pushedCount);
    }

    @Test
    public void deleteVsEditResolvesByTimestampWithDeleteTieBreaker() throws Exception {
        FakeRemoteServer server = new FakeRemoteServer();
        FakeLocalStore device1 = new FakeLocalStore();
        FakeLocalStore device2 = new FakeLocalStore();
        SyncEngine engine1 = new SyncEngine(device1, server);
        SyncEngine engine2 = new SyncEngine(device2, server);

        // Device 1 deletes at t=2000; Device 2 has a newer edit at t=4000 -> edit wins
        device1.putLocal("userA", folder("f1", "Push", 2000L, 1), true);
        device2.putLocal("userA", folder("f1", "Push Edited", 4000L, 0), true);

        engine1.sync("userA", "token_userA");
        engine2.sync("userA", "token_userA");
        engine1.sync("userA", "token_userA");

        assertEquals(0, device1.foldersByUser.get("userA").get("f1").is_deleted);
        assertEquals("Push Edited", device1.foldersByUser.get("userA").get("f1").name);

        // Now Device 2 deletes at same timestamp t=4000 -> delete wins tie
        device2.putLocal("userA", folder("f1", "Push Edited", 4000L, 1), true);
        engine2.sync("userA", "token_userA");
        assertEquals(1, server.folders.get("f1").is_deleted);
    }

    @Test
    public void userACannotTouchOrReadUserBRows() throws Exception {
        FakeRemoteServer server = new FakeRemoteServer();
        FakeLocalStore storeA = new FakeLocalStore();
        FakeLocalStore storeB = new FakeLocalStore();
        SyncEngine engineA = new SyncEngine(storeA, server);
        SyncEngine engineB = new SyncEngine(storeB, server);

        storeA.putLocal("userA", folder("f_a", "A Secret", 2000L, 0), true);
        engineA.sync("userA", "token_userA");

        // User B attempts to push a tombstone for User A's row ID "f_a"
        storeB.putLocal("userB", folder("f_a", "Hijacked", 9999L, 1), true);
        SyncEngine.SyncResult resB = engineB.sync("userB", "token_userB");

        assertEquals(0, resB.pushedCount);
        assertEquals(0, resB.pulledCount);
        assertTrue(Boolean.TRUE.equals(storeB.dirtyFlags.get("userB:f_a"))); // rejected, not marked synced
        assertEquals(0, server.folders.get("f_a").is_deleted);
        assertEquals("A Secret", server.folders.get("f_a").name);
        assertEquals("userA", server.folders.get("f_a").user_id);
    }

    @Test
    public void forbiddenPushThrowsForbiddenWithoutWipingLocalDirtyData() {
        FakeLocalStore storeB = new FakeLocalStore();
        storeB.putLocal("userB", folder("f_a", "Hijacked", 9999L, 1), true);
        SyncEngine.RemoteSyncGateway strictGateway = new SyncEngine.RemoteSyncGateway() {
            @NonNull
            @Override
            public SyncDtos.PushResponse push(@NonNull String accessToken, @NonNull SyncDtos.PushRequest request)
                    throws SyncEngine.ForbiddenException {
                throw new SyncEngine.ForbiddenException("403");
            }

            @NonNull
            @Override
            public SyncDtos.PullResponse pull(@NonNull String accessToken, long sinceMs) {
                return new SyncDtos.PullResponse();
            }
        };

        boolean threwForbidden = false;
        try {
            new SyncEngine(storeB, strictGateway).sync("userB", "token_userB");
        } catch (SyncEngine.ForbiddenException ex) {
            threwForbidden = true;
        } catch (Exception ignored) {
        }
        assertTrue(threwForbidden);
        assertTrue(Boolean.TRUE.equals(storeB.dirtyFlags.get("userB:f_a")));
    }
}
