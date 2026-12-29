package com.example.galaw.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Strips backend URLs, hostnames, cloud provider names, and database engine internals
 * from user-facing messages and exceptions while preserving actionable error reasons.
 */
public final class ErrorSanitizer {

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s\\)\\],;\"']+", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOST_PATTERN = Pattern.compile(
            "\\b[a-zA-Z0-9-]+\\.(?:workers\\.dev|cloudflare\\.com|pages\\.dev|r2\\.dev|googleapis\\.com)(?::\\d+)?\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern IPV4_PATTERN = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?\\b");
    private static final Pattern LOCALHOST_PATTERN = Pattern.compile("\\blocalhost(?::\\d+)?\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern INFRA_TERMS_PATTERN = Pattern.compile(
            "(?i)\\b(cloudflare|workers?|d1database|d1|kv_auth|kv|wrangler|resend|roomdatabase|room|sqlite(?:database|exception)?|androidx\\.room|gemini)\\b"
    );
    private static final Pattern SQL_FRAGMENT_PATTERN = Pattern.compile(
            "(?i)\\b(SELECT\\s+.+?\\s+FROM\\s+\\w+|INSERT\\s+INTO\\s+\\w+|UPDATE\\s+\\w+\\s+SET|DELETE\\s+FROM\\s+\\w+)\\b"
    );

    private ErrorSanitizer() {
    }

    @NonNull
    public static String fromThrowable(@Nullable Throwable throwable) {
        if (throwable == null) {
            return "Unknown error occurred.";
        }
        String msg = throwable.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = throwable.getClass().getSimpleName();
        }
        String lower = msg.toLowerCase();
        if (lower.contains("unable to resolve host") || lower.contains("unknownhost")) {
            return "No internet connection or server unreachable.";
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "Connection timed out. Please try again.";
        }
        if (lower.contains("failed to connect") || lower.contains("econnrefused")) {
            return "Unable to reach the server. Please try again later.";
        }
        return sanitize(msg);
    }

    @NonNull
    public static String fromHttpError(int httpCode, @Nullable String rawBody) {
        String extracted = extractJsonError(rawBody);
        if (extracted != null && !extracted.isEmpty()) {
            return sanitize(extracted + " (HTTP " + httpCode + ")");
        }
        return sanitize("Request failed (HTTP " + httpCode + ")");
    }

    @Nullable
    static String extractJsonError(@Nullable String rawBody) {
        if (rawBody == null) {
            return null;
        }
        String trimmed = rawBody.trim();
        if (!trimmed.startsWith("{")) {
            return trimmed.isEmpty() ? null : trimmed;
        }
        try {
            JsonElement elem = JsonParser.parseString(trimmed);
            if (elem.isJsonObject()) {
                JsonObject obj = elem.getAsJsonObject();
                if (obj.has("error") && !obj.get("error").isJsonNull()) {
                    return obj.get("error").getAsString();
                }
                if (obj.has("message") && !obj.get("message").isJsonNull()) {
                    return obj.get("message").getAsString();
                }
            }
        } catch (Exception ignored) {
            return trimmed;
        }
        return null;
    }

    @NonNull
    public static String sanitize(@Nullable String raw) {
        if (raw == null) {
            return "Unknown error occurred.";
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return "Unknown error occurred.";
        }
        s = URL_PATTERN.matcher(s).replaceAll("server");
        s = HOST_PATTERN.matcher(s).replaceAll("server");
        s = IPV4_PATTERN.matcher(s).replaceAll("server");
        s = LOCALHOST_PATTERN.matcher(s).replaceAll("server");
        s = SQL_FRAGMENT_PATTERN.matcher(s).replaceAll("[storage query]");

        Matcher infraMatcher = INFRA_TERMS_PATTERN.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (infraMatcher.find()) {
            String token = infraMatcher.group(1);
            String lower = token != null ? token.toLowerCase() : "";
            String replacement;
            if (lower.contains("room") || lower.contains("sqlite")) {
                replacement = "local storage";
            } else if (lower.equals("d1") || lower.equals("d1database") || lower.startsWith("kv")) {
                replacement = "cloud storage";
            } else if (lower.equals("resend")) {
                replacement = "email service";
            } else {
                replacement = "service";
            }
            infraMatcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        infraMatcher.appendTail(sb);
        s = sb.toString().replaceAll("\\s{2,}", " ").trim();
        return s.isEmpty() ? "Unexpected application error." : s;
    }
}
