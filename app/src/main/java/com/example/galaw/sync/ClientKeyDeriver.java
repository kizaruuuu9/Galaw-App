package com.example.galaw.sync;

import androidx.annotation.NonNull;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Derives a deterministic clientKey on-device so raw passwords never leave the phone.
 */
public final class ClientKeyDeriver {

    private static final int ITERATIONS = 100_000;
    private static final int KEY_LENGTH_BITS = 256;

    private ClientKeyDeriver() {
    }

    @NonNull
    public static String deriveClientKey(@NonNull String email, @NonNull String password) {
        String normalizedEmail = email.trim().toLowerCase(Locale.US);
        byte[] salt = ("galaw:auth:" + normalizedEmail).getBytes(StandardCharsets.UTF_8);
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] bytes = factory.generateSecret(spec).getEncoded();
            return toHex(bytes);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }
}
