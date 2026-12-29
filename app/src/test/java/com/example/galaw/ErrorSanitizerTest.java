package com.example.galaw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.galaw.common.ErrorSanitizer;
import org.junit.Test;

public class ErrorSanitizerTest {

    @Test
    public void sanitize_stripsUrlsHostnamesAndInfraNamesWhileKeepingReason() {
        String raw = "Failed to connect to https://galaw-worker.flexjunkie066.workers.dev/auth/login "
                + "(Cloudflare D1 SQLite Room KV Resend error): Invalid email or password";
        String clean = ErrorSanitizer.sanitize(raw);

        assertFalse(clean.contains("https://"));
        assertFalse(clean.contains("workers.dev"));
        assertFalse(clean.contains("flexjunkie"));
        assertFalse(clean.toLowerCase().contains("cloudflare"));
        assertFalse(clean.toLowerCase().contains("worker"));
        assertFalse(clean.toLowerCase().contains("sqlite"));
        assertFalse(clean.toLowerCase().contains("room"));
        assertFalse(clean.toLowerCase().contains("resend"));
        assertTrue(clean.contains("Invalid email or password"));
    }

    @Test
    public void fromHttpError_extractsJsonErrorFieldCleanly() {
        String body = "{\"error\":\"Email already registered\"}";
        assertEquals("Email already registered (HTTP 409)", ErrorSanitizer.fromHttpError(409, body));
    }

    @Test
    public void fromThrowable_convertsHostResolutionErrors() {
        Exception ex = new Exception("Unable to resolve host \"galaw-worker.flexjunkie066.workers.dev\": No address");
        String msg = ErrorSanitizer.fromThrowable(ex);
        assertEquals("No internet connection or server unreachable.", msg);
    }
}
