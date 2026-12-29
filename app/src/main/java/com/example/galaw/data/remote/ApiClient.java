package com.example.galaw.data.remote;

import androidx.annotation.NonNull;
import com.example.galaw.common.ErrorSanitizer;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {

    private static final OkHttpClient SHARED_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(chain -> {
                try {
                    Response response = chain.proceed(chain.request());
                    return response;
                } catch (IOException e) {
                    throw new IOException(ErrorSanitizer.fromThrowable(e), e);
                }
            })
            .build();

    private ApiClient() {
    }

    @NonNull
    public static GalawApiService create(@NonNull String baseUrl) {
        String normalized = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        return new Retrofit.Builder()
                .baseUrl(normalized)
                .client(SHARED_CLIENT)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(GalawApiService.class);
    }
}
