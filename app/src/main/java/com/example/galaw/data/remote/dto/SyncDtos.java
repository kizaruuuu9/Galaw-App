package com.example.galaw.data.remote.dto;

import java.util.ArrayList;
import java.util.List;

public final class SyncDtos {

    private SyncDtos() {
    }

    public static class ExerciseDto {
        public String id;
        public String user_id;
        public String name;
        public String category;
        public String equipment;
        public String instructions;
        public String primary_muscles_json;
        public String secondary_muscles_json;
        public String exercise_type;
        public String profile;
        public String position;
        public int is_custom;
        public int is_unilateral;
        public int is_alternating;
        public int track_bodyweight;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class FolderDto {
        public String id;
        public String user_id;
        public String name;
        public int sort_order;
        public int is_expanded;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class TemplateDto {
        public String id;
        public String user_id;
        public String folder_id;
        public String name;
        public String split_tag;
        public int is_edited;
        public int scheduled_days_mask;
        public int sort_order;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class TemplateExerciseDto {
        public String id;
        public String user_id;
        public String template_id;
        public String exercise_id;
        public int superset_group;
        public int superset_index;
        public int sort_order;
        public int target_sets;
        public int rep_min;
        public int rep_max;
        public Integer target_rir;
        public int rest_seconds;
        public String tempo;
        public String alternative_exercise_ids_json;
        public String notes;
        public int is_unilateral;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class SessionDto {
        public String id;
        public String user_id;
        public String template_id;
        public String name;
        public long started_at_ms;
        public Long ended_at_ms;
        public String notes;
        public int is_unilateral;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class LoggedSetDto {
        public String id;
        public String user_id;
        public String session_id;
        public String exercise_id;
        public int set_index;
        public double weight_kg;
        public int reps;
        public double distance_m;
        public int duration_sec;
        public Integer rir;
        public int is_warmup;
        public int is_completed;
        public String side;
        public Long completed_at_ms;
        public long created_at_ms;
        public long updated_at_ms;
        public int is_deleted;
    }

    public static class PushRequest {
        public List<ExerciseDto> exercises = new ArrayList<>();
        public List<FolderDto> workoutFolders = new ArrayList<>();
        public List<TemplateDto> workoutTemplates = new ArrayList<>();
        public List<TemplateExerciseDto> templateExercises = new ArrayList<>();
        public List<SessionDto> workoutSessions = new ArrayList<>();
        public List<LoggedSetDto> loggedSets = new ArrayList<>();
    }

    public static class PushResponse {
        public List<String> acceptedIds = new ArrayList<>();
        public List<String> rejectedIds = new ArrayList<>();
        public long serverTimeMs;
    }

    public static class PullResponse {
        public long cursorMs;
        public List<ExerciseDto> exercises = new ArrayList<>();
        public List<FolderDto> workoutFolders = new ArrayList<>();
        public List<TemplateDto> workoutTemplates = new ArrayList<>();
        public List<TemplateExerciseDto> templateExercises = new ArrayList<>();
        public List<SessionDto> workoutSessions = new ArrayList<>();
        public List<LoggedSetDto> loggedSets = new ArrayList<>();
    }
}
