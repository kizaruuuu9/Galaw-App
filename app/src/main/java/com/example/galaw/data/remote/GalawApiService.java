package com.example.galaw.data.remote;

import com.example.galaw.data.remote.dto.AuthDtos;
import com.example.galaw.data.remote.dto.SyncDtos;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface GalawApiService {

    @POST("auth/register")
    Call<AuthDtos.AuthResponse> register(@Body AuthDtos.AuthRequest body);

    @POST("auth/login")
    Call<AuthDtos.AuthResponse> login(@Body AuthDtos.AuthRequest body);

    @POST("auth/google")
    Call<AuthDtos.AuthResponse> googleAuth(@Body AuthDtos.GoogleAuthRequest body);

    @POST("auth/refresh")
    Call<AuthDtos.AuthResponse> refresh(@Body AuthDtos.RefreshRequest body);

    @POST("auth/logout")
    Call<AuthDtos.OkResponse> logout(@Body AuthDtos.RefreshRequest body);

    @POST("auth/forgot-password")
    Call<AuthDtos.OkResponse> forgotPassword(@Body AuthDtos.ForgotPasswordRequest body);

    @POST("auth/reset-password")
    Call<AuthDtos.OkResponse> resetPassword(@Body AuthDtos.ResetPasswordRequest body);

    @POST("sync/push")
    Call<SyncDtos.PushResponse> push(
            @Header("Authorization") String bearerToken,
            @Body SyncDtos.PushRequest body
    );

    @GET("sync/pull")
    Call<SyncDtos.PullResponse> pull(
            @Header("Authorization") String bearerToken,
            @Query("since") long sinceMs
    );

    @POST("assistant/chat")
    Call<AuthDtos.AssistantChatResponse> assistantChat(
            @Header("Authorization") String bearerToken,
            @Body AuthDtos.AssistantChatRequest body
    );
}
