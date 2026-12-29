package com.example.galaw.ui.workouts;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.data.repo.WorkoutRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class WorkoutsViewModel extends AndroidViewModel {

    public static class FolderWithTemplates {
        public final WorkoutFolderEntity folder;
        public final List<WorkoutTemplateSummary> templates;

        public FolderWithTemplates(WorkoutFolderEntity folder, List<WorkoutTemplateSummary> templates) {
            this.folder = folder;
            this.templates = templates;
        }
    }

    public abstract static class ListRow {
        public static final int TYPE_FOLDER = 0;
        public static final int TYPE_WORKOUT = 1;

        public abstract int getType();
    }

    public static final class FolderRow extends ListRow {
        public final WorkoutFolderEntity folder;
        public final int workoutCount;

        public FolderRow(WorkoutFolderEntity folder, int workoutCount) {
            this.folder = folder;
            this.workoutCount = workoutCount;
        }

        @Override
        public int getType() {
            return TYPE_FOLDER;
        }
    }

    public static final class WorkoutRow extends ListRow {
        public final WorkoutTemplateSummary summary;

        public WorkoutRow(WorkoutTemplateSummary summary) {
            this.summary = summary;
        }

        @Override
        public int getType() {
            return TYPE_WORKOUT;
        }
    }

    private final WorkoutRepository repository;
    private final String userId;
    private final LiveData<List<WorkoutFolderEntity>> foldersSource;
    private final LiveData<List<WorkoutTemplateSummary>> templatesSource;
    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<Boolean> editedOnlyFilter = new MutableLiveData<>(false);
    private final MediatorLiveData<List<ListRow>> rows = new MediatorLiveData<>();

    public WorkoutsViewModel(@NonNull Application application) {
        super(application);
        userId = new com.example.galaw.sync.TokenStore(application).getActiveUserId();
        repository = new WorkoutRepository(application);
        foldersSource = repository.observeFolders(userId);
        templatesSource = repository.observeTemplateSummaries(userId);

        rows.addSource(foldersSource, folders -> rebuildRows());
        rows.addSource(templatesSource, templates -> rebuildRows());
        rows.addSource(searchQuery, q -> rebuildRows());
        rows.addSource(editedOnlyFilter, editedOnly -> rebuildRows());
    }

    public LiveData<List<ListRow>> getRows() {
        return rows;
    }

    public LiveData<List<WorkoutFolderEntity>> getFolders() {
        return foldersSource;
    }

    public void setSearchQuery(@NonNull String query) {
        searchQuery.setValue(query);
    }

    public boolean toggleEditedOnlyFilter() {
        boolean next = !Boolean.TRUE.equals(editedOnlyFilter.getValue());
        editedOnlyFilter.setValue(next);
        return next;
    }

    public boolean hasActiveSearchOrFilter() {
        String q = searchQuery.getValue();
        return (q != null && !q.trim().isEmpty()) || Boolean.TRUE.equals(editedOnlyFilter.getValue());
    }

    public void toggleFolderExpanded(@NonNull WorkoutFolderEntity folder) {
        repository.setFolderExpanded(folder.id, userId, folder.isExpanded == 0);
    }

    public void createFolder(@NonNull String name) {
        if (!name.trim().isEmpty()) {
            repository.createFolder(userId, name);
        }
    }

    public void renameFolder(@NonNull String folderId, @NonNull String newName) {
        if (!newName.trim().isEmpty()) {
            repository.renameFolder(folderId, userId, newName);
        }
    }

    public void deleteFolder(@NonNull String folderId) {
        repository.softDeleteFolderCascade(folderId, userId);
    }

    public void createTemplate(@Nullable String folderId, @NonNull String name, @Nullable String splitTag) {
        if (!name.trim().isEmpty()) {
            repository.createTemplate(userId, folderId, name, splitTag);
        }
    }

    public void renameTemplate(@NonNull String templateId, @NonNull String newName) {
        if (!newName.trim().isEmpty()) {
            repository.renameTemplate(templateId, userId, newName);
        }
    }

    public void duplicateTemplate(@NonNull String templateId) {
        repository.duplicateTemplate(templateId, userId);
    }

    public void deleteTemplate(@NonNull String templateId) {
        repository.softDeleteTemplateCascade(templateId, userId);
    }

    private void rebuildRows() {
        List<WorkoutFolderEntity> folders = foldersSource.getValue();
        List<WorkoutTemplateSummary> templates = templatesSource.getValue();
        if (folders == null || templates == null) {
            return;
        }
        String q = searchQuery.getValue() == null ? "" : searchQuery.getValue().trim().toLowerCase(Locale.US);
        boolean editedOnly = Boolean.TRUE.equals(editedOnlyFilter.getValue());

        Map<String, List<WorkoutTemplateSummary>> byFolder = new HashMap<>();
        List<WorkoutTemplateSummary> uncategorized = new ArrayList<>();

        for (WorkoutTemplateSummary t : templates) {
            if (editedOnly && t.template.isEdited == 0) {
                continue;
            }
            if (!q.isEmpty() && !t.template.name.toLowerCase(Locale.US).contains(q)) {
                continue;
            }
            if (t.template.folderId == null) {
                uncategorized.add(t);
            } else {
                byFolder.computeIfAbsent(t.template.folderId, k -> new ArrayList<>()).add(t);
            }
        }

        List<ListRow> result = new ArrayList<>();
        for (WorkoutFolderEntity folder : folders) {
            List<WorkoutTemplateSummary> folderTemplates = byFolder.get(folder.id);
            if (folderTemplates == null) {
                folderTemplates = new ArrayList<>();
            }
            if (!q.isEmpty() && folderTemplates.isEmpty()) {
                continue;
            }
            result.add(new FolderRow(folder, folderTemplates.size()));
            if (folder.isExpanded == 1 || !q.isEmpty()) {
                for (WorkoutTemplateSummary t : folderTemplates) {
                    result.add(new WorkoutRow(t));
                }
            }
        }
        for (WorkoutTemplateSummary t : uncategorized) {
            result.add(new WorkoutRow(t));
        }
        rows.setValue(result);
    }
}
