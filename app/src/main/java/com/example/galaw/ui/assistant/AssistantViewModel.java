package com.example.galaw.ui.assistant;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.common.ErrorSanitizer;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.dao.SessionDao;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.remote.ApiClient;
import com.example.galaw.data.remote.GalawApiService;
import com.example.galaw.data.remote.dto.AuthDtos;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.ui.common.UnitPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Response;

public class AssistantViewModel extends AndroidViewModel {

    public static final class ChatEntry {
        public final boolean fromUser;
        public final String text;

        public ChatEntry(boolean fromUser, @NonNull String text) {
            this.fromUser = fromUser;
            this.text = text;
        }
    }

    private static final long CLIENT_COOLDOWN_MS = 3000L;
    private static final int MAX_CLIENT_HISTORY = 4;
    private static final String PREFS_FAQ_CACHE = "galaw_assistant_local_cache";

    private final TokenStore tokenStore;
    private final SessionDao sessionDao;
    private final SharedPreferences faqCache;

    private final List<ChatEntry> conversation = new ArrayList<>();
    private final MutableLiveData<List<ChatEntry>> messagesLive = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorEvent = new MutableLiveData<>();
    private long lastApiRequestMs = 0L;

    public AssistantViewModel(@NonNull Application application) {
        super(application);
        tokenStore = new TokenStore(application);
        sessionDao = AppDatabase.getInstance(application).sessionDao();
        faqCache = application.getSharedPreferences(PREFS_FAQ_CACHE, Context.MODE_PRIVATE);

        conversation.add(new ChatEntry(
                false,
                "Hi! I'm your Galaw Assistant. Ask me how to use the app or check your logged workout progress."
        ));
        messagesLive.setValue(new ArrayList<>(conversation));
    }

    public LiveData<List<ChatEntry>> getMessages() {
        return messagesLive;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getErrorEvent() {
        return errorEvent;
    }

    public void clearErrorEvent() {
        errorEvent.setValue(null);
    }

    public void sendQuestion(@NonNull String rawQuestion) {
        String question = rawQuestion.trim();
        if (question.isEmpty() || Boolean.TRUE.equals(loading.getValue())) {
            return;
        }

        conversation.add(new ChatEntry(true, question));
        messagesLive.setValue(new ArrayList<>(conversation));

        // 1. Local FAQ quick answer (zero network / zero API quota)
        String faqReply = AssistantFaqEngine.matchLocalFaq(question);
        if (faqReply != null) {
            appendAssistantReply(faqReply);
            return;
        }

        // 2. Local cache for identical general app questions
        boolean isPersonal = AssistantFaqEngine.isPersonalProgressQuestion(question);
        String cacheKey = "q_" + question.toLowerCase(Locale.US).replaceAll("\\s+", " ");
        if (!isPersonal) {
            String cachedReply = faqCache.getString(cacheKey, null);
            if (cachedReply != null && !cachedReply.isEmpty()) {
                appendAssistantReply(cachedReply);
                return;
            }
        }

        // 3. Client-side cooldown guard
        long now = System.currentTimeMillis();
        if (now - lastApiRequestMs < CLIENT_COOLDOWN_MS) {
            appendAssistantReply("Please wait a couple seconds before sending another question.");
            return;
        }
        lastApiRequestMs = now;
        loading.setValue(true);

        AppDatabase.ioExecutor().execute(() -> {
            String userId = tokenStore.getActiveUserId();
            boolean useLbs = UnitPreferences.isLbs(getApplication());
            List<WorkoutSessionEntity> completedSessions = sessionDao.getCompletedSessionsSync(userId);
            List<LoggedSetWithExercise> recentSets = sessionDao.getRecentCompletedSetsWithExerciseSync(userId);
            String compactSummary = AssistantFaqEngine.buildCompactProgressSummary(
                    completedSessions, recentSets, useLbs, question
            );

            String accessToken = tokenStore.getAccessToken();
            if (accessToken == null || accessToken.isEmpty()) {
                if (isPersonal) {
                    appendAssistantReply(compactSummary);
                } else {
                    appendAssistantReply("Sign in to ask custom questions, or tap one of the quick help topics above.");
                }
                loading.postValue(false);
                return;
            }

            try {
                List<AuthDtos.ChatMessageDto> history = buildRecentHistoryDto();
                GalawApiService api = ApiClient.create(tokenStore.getWorkerBaseUrl());
                Response<AuthDtos.AssistantChatResponse> res = api.assistantChat(
                        "Bearer " + accessToken,
                        new AuthDtos.AssistantChatRequest(question, history, compactSummary)
                ).execute();

                if (res.code() == 401) {
                    String refreshed = tryRefreshAccessToken(api);
                    if (refreshed != null) {
                        res = api.assistantChat(
                                "Bearer " + refreshed,
                                new AuthDtos.AssistantChatRequest(question, history, compactSummary)
                        ).execute();
                    }
                }

                if (res.isSuccessful() && res.body() != null && res.body().reply != null) {
                    String reply = ErrorSanitizer.sanitize(res.body().reply);
                    if (!isPersonal) {
                        faqCache.edit().putString(cacheKey, reply).apply();
                    }
                    appendAssistantReply(reply);
                } else if (res.code() == 429) {
                    appendAssistantReply(
                            "The assistant is temporarily busy due to high demand. Please try again in a moment."
                    );
                } else {
                    String errBody = readErrorBody(res);
                    String safeErr = ErrorSanitizer.fromHttpError(res.code(), errBody);
                    if (isPersonal) {
                        appendAssistantReply("Here is your offline workout snapshot:\n\n" + compactSummary);
                    } else {
                        errorEvent.postValue(safeErr);
                    }
                }
            } catch (Exception e) {
                if (isPersonal) {
                    appendAssistantReply("You appear to be offline. Here is your saved workout summary:\n\n" + compactSummary);
                } else {
                    appendAssistantReply(
                            "You appear to be offline. Try one of the quick help topics above or reconnect to ask custom questions."
                    );
                }
            } finally {
                loading.postValue(false);
            }
        });
    }

    private void appendAssistantReply(@NonNull String text) {
        synchronized (conversation) {
            conversation.add(new ChatEntry(false, text));
            messagesLive.postValue(new ArrayList<>(conversation));
        }
    }

    @NonNull
    private List<AuthDtos.ChatMessageDto> buildRecentHistoryDto() {
        List<AuthDtos.ChatMessageDto> list = new ArrayList<>();
        // Exclude the latest user question that is passed separately as `message`
        int end = Math.max(0, conversation.size() - 1);
        int start = Math.max(1, end - MAX_CLIENT_HISTORY);
        for (int i = start; i < end; i++) {
            ChatEntry entry = conversation.get(i);
            list.add(new AuthDtos.ChatMessageDto(entry.fromUser ? "user" : "assistant", entry.text));
        }
        return list;
    }

    @Nullable
    private String tryRefreshAccessToken(@NonNull GalawApiService api) {
        String refresh = tokenStore.getRefreshToken();
        if (refresh == null || refresh.isEmpty()) {
            return null;
        }
        try {
            Response<AuthDtos.AuthResponse> res = api.refresh(new AuthDtos.RefreshRequest(refresh)).execute();
            if (res.isSuccessful() && res.body() != null && res.body().accessToken != null) {
                AuthDtos.AuthResponse body = res.body();
                tokenStore.saveSession(body.accessToken, body.refreshToken, body.userId, body.email);
                return body.accessToken;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    @Nullable
    private static String readErrorBody(@NonNull Response<?> res) {
        try {
            return res.errorBody() != null ? res.errorBody().string() : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
