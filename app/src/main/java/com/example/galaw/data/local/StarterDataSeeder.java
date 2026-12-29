package com.example.galaw.data.local;

/**
 * Holds canonical system and fallback local user identifiers.
 * User-owned folders, templates, sessions, and sets are never pre-seeded;
 * every new user starts with an empty workout library and only the shared
 * global exercise catalog from {@link ExerciseLibrarySeeder}.
 */
public final class StarterDataSeeder {

    public static final String LOCAL_GUEST_USER_ID = "local_guest";
    public static final String SYSTEM_USER_ID = "system";

    private StarterDataSeeder() {
    }
}
