package com.example.galaw.data.remote.dto;

public final class AuthDtos {

    private AuthDtos() {
    }

    public static class AuthRequest {
        public String email;
        public String clientKey;

        public AuthRequest(String email, String clientKey) {
            this.email = email;
            this.clientKey = clientKey;
        }
    }

    public static class GoogleAuthRequest {
        public String idToken;
        public String mode;

        public GoogleAuthRequest(String idToken, String mode) {
            this.idToken = idToken;
            this.mode = mode;
        }
    }

    public static class RefreshRequest {
        public String refreshToken;

        public RefreshRequest(String refreshToken) {
            this.refreshToken = refreshToken;
        }
    }

    public static class ForgotPasswordRequest {
        public String email;

        public ForgotPasswordRequest(String email) {
            this.email = email;
        }
    }

    public static class ResetPasswordRequest {
        public String email;
        public String code;
        public String newClientKey;

        public ResetPasswordRequest(String email, String code, String newClientKey) {
            this.email = email;
            this.code = code;
            this.newClientKey = newClientKey;
        }
    }

    public static class AuthResponse {
        public String accessToken;
        public String refreshToken;
        public String userId;
        public String email;
        public String error;
    }

    public static class OkResponse {
        public boolean ok;
        public String error;
    }

    public static class ChatMessageDto {
        public String role;
        public String text;

        public ChatMessageDto(String role, String text) {
            this.role = role;
            this.text = text;
        }
    }

    public static class AssistantChatRequest {
        public String message;
        public java.util.List<ChatMessageDto> history;
        public String workoutSummary;

        public AssistantChatRequest(
                String message,
                java.util.List<ChatMessageDto> history,
                String workoutSummary
        ) {
            this.message = message;
            this.history = history;
            this.workoutSummary = workoutSummary;
        }
    }

    public static class AssistantChatResponse {
        public String reply;
        public boolean cached;
        public String error;
    }
}
