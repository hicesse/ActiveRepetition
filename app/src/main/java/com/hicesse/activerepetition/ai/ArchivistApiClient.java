package com.hicesse.activerepetition.ai;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight HTTP client for Card #00 Cloudflare Worker proxy ({@code POST /v1/chat}).
 * Authenticates every call with the signed-in user's Firebase ID Token.
 */
public final class ArchivistApiClient {

    public static final int MAX_HISTORY_TURNS = 8;
    public static final String MODE_CHAT = "chat";
    public static final String MODE_GENERATE_NOTES = "generate_notes";
    private static final int CONNECT_TIMEOUT_MS = 12_000;
    private static final int READ_TIMEOUT_MS = 28_000;
    private static final int READ_TIMEOUT_MS_NOTES = 38_000;
    private static final int READ_TIMEOUT_MS_MULTIMODAL = 48_000;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static final class ChatResponse {
        private final String reply;
        private final List<DraftCard> cards;
        private final String model;
        private final int remainingDay;

        public ChatResponse(
                @NonNull String reply,
                @NonNull List<DraftCard> cards,
                @NonNull String model,
                int remainingDay
        ) {
            this.reply = reply;
            this.cards = cards;
            this.model = model;
            this.remainingDay = remainingDay;
        }

        @NonNull
        public String getReply() {
            return reply;
        }

        @NonNull
        public List<DraftCard> getCards() {
            return cards;
        }

        @NonNull
        public String getModel() {
            return model;
        }

        public int getRemainingDay() {
            return remainingDay;
        }
    }

    public interface Callback {
        void onSuccess(@NonNull ChatResponse response);
        void onError(@NonNull String message);
    }

    public void sendMessage(
            @NonNull Context context,
            @NonNull String userMessage,
            @NonNull List<ChatMessage> history,
            @Nullable StudyContextSnapshot snapshot,
            @NonNull Callback callback
    ) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            postError(callback, "Please sign in with your verified Google account to chat with Card #00.");
            return;
        }

        String baseUrl = ArchivistConfigPreferences.getProxyBaseUrl(context);
        String requestPayload = buildRequestJson(userMessage, history, snapshot);
        requestWithToken(user, baseUrl, requestPayload, READ_TIMEOUT_MS, false, callback);
    }

    public void generateCardsFromNotes(
            @NonNull Context context,
            @NonNull String notes,
            int targetCardCount,
            @Nullable String targetSubject,
            @Nullable StudyContextSnapshot snapshot,
            @NonNull Callback callback
    ) {
        generateCardsFromNotesOrImage(
                context,
                notes,
                null,
                null,
                targetCardCount,
                targetSubject,
                snapshot,
                callback
        );
    }

    public void generateCardsFromNotesOrImage(
            @NonNull Context context,
            @Nullable String notes,
            @Nullable String imageBase64,
            @Nullable String imageMimeType,
            int targetCardCount,
            @Nullable String targetSubject,
            @Nullable StudyContextSnapshot snapshot,
            @NonNull Callback callback
    ) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            postError(callback, "Please sign in with your verified Google account to chat with Card #00.");
            return;
        }

        String baseUrl = ArchivistConfigPreferences.getProxyBaseUrl(context);
        String requestPayload = buildNotesOrImageRequestJson(
                notes, imageBase64, imageMimeType, targetCardCount, targetSubject, snapshot);
        boolean hasImage = imageBase64 != null && !imageBase64.trim().isEmpty();
        int readTimeoutMs = hasImage ? READ_TIMEOUT_MS_MULTIMODAL : READ_TIMEOUT_MS_NOTES;
        requestWithToken(user, baseUrl, requestPayload, readTimeoutMs, false, callback);
    }

    private void requestWithToken(
            @NonNull FirebaseUser user,
            @NonNull String baseUrl,
            @NonNull String requestPayload,
            int readTimeoutMs,
            boolean forceRefreshToken,
            @NonNull Callback callback
    ) {
        user.getIdToken(forceRefreshToken)
                .addOnSuccessListener(result -> {
                    String token = result != null ? result.getToken() : null;
                    if (token == null || token.trim().isEmpty()) {
                        postError(callback, "Could not verify your sign-in session. Please try again.");
                        return;
                    }
                    executor.execute(() -> executeHttpCall(
                            user, baseUrl, token, requestPayload, readTimeoutMs, forceRefreshToken, callback));
                })
                .addOnFailureListener(e -> postError(
                        callback,
                        "Could not refresh your sign-in token. Check your connection and try again."
                ));
    }

    private void executeHttpCall(
            @NonNull FirebaseUser user,
            @NonNull String baseUrl,
            @NonNull String idToken,
            @NonNull String requestPayload,
            int readTimeoutMs,
            boolean alreadyRefreshedToken,
            @NonNull Callback callback
    ) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + "/v1/chat");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(readTimeoutMs);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + idToken);

            byte[] bodyBytes = requestPayload.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyBytes);
                os.flush();
            }

            int status = conn.getResponseCode();
            InputStream stream = (status >= 200 && status < 300)
                    ? conn.getInputStream()
                    : conn.getErrorStream();
            String responseBody = readStream(stream);

            if (status == 401 && !alreadyRefreshedToken) {
                mainHandler.post(() -> requestWithToken(
                        user, baseUrl, requestPayload, readTimeoutMs, true, callback));
                return;
            }

            if (status >= 200 && status < 300) {
                ChatResponse parsed = parseSuccessResponse(responseBody);
                postSuccess(callback, parsed);
            } else {
                postError(callback, parseErrorMessage(status, responseBody));
            }
        } catch (UnknownHostException e) {
            postError(callback, "You appear to be offline. Connect to the internet to ask Card #00.");
        } catch (SocketTimeoutException e) {
            postError(callback, "Card #00 took too long to respond. Please try again.");
        } catch (IOException e) {
            postError(callback, "Network error while contacting Card #00. Please try again.");
        } catch (Exception e) {
            postError(callback, "Unexpected error while parsing Card #00's response.");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private void postSuccess(@NonNull Callback callback, @NonNull ChatResponse response) {
        mainHandler.post(() -> callback.onSuccess(response));
    }

    private void postError(@NonNull Callback callback, @NonNull String message) {
        mainHandler.post(() -> callback.onError(message));
    }

    @NonNull
    public static String buildRequestJson(
            @NonNull String userMessage,
            @NonNull List<ChatMessage> history,
            @Nullable StudyContextSnapshot snapshot
    ) {
        JSONObject root = new JSONObject();
        try {
            root.put("message", userMessage.trim());

            JSONArray histArr = new JSONArray();
            int start = Math.max(0, history.size() - MAX_HISTORY_TURNS);
            for (int i = start; i < history.size(); i++) {
                ChatMessage msg = history.get(i);
                if (msg == null || msg.getText().trim().isEmpty()) continue;
                JSONObject item = new JSONObject();
                item.put("role", msg.isUser() ? "user" : "assistant");
                item.put("text", msg.getText());
                histArr.put(item);
            }
            root.put("history", histArr);

            if (snapshot != null) {
                root.put("context", snapshot.toJson());
            }
        } catch (JSONException ignored) {
            return "{\"message\":\"\"}";
        }
        return root.toString();
    }

    @NonNull
    public static String buildNotesRequestJson(
            @NonNull String notes,
            int targetCardCount,
            @Nullable String targetSubject,
            @Nullable StudyContextSnapshot snapshot
    ) {
        return buildNotesOrImageRequestJson(
                notes, null, null, targetCardCount, targetSubject, snapshot);
    }

    @NonNull
    public static String buildNotesOrImageRequestJson(
            @Nullable String notes,
            @Nullable String imageBase64,
            @Nullable String imageMimeType,
            int targetCardCount,
            @Nullable String targetSubject,
            @Nullable StudyContextSnapshot snapshot
    ) {
        int clampedCount = com.hicesse.activerepetition.domain.NotesGenerationPolicy
                .clampCardCount(targetCardCount);
        JSONObject root = new JSONObject();
        try {
            root.put("mode", MODE_GENERATE_NOTES);
            root.put("message", notes != null ? notes.trim() : "");
            if (imageBase64 != null && !imageBase64.trim().isEmpty()
                    && imageMimeType != null && !imageMimeType.trim().isEmpty()) {
                root.put("imageBase64", imageBase64.trim());
                root.put("imageMimeType", imageMimeType.trim());
            }
            root.put("targetCardCount", clampedCount);
            if (targetSubject != null && !targetSubject.trim().isEmpty()) {
                root.put("targetSubject", targetSubject.trim());
            }
            root.put("history", new JSONArray());
            if (snapshot != null) {
                root.put("context", snapshot.toJson());
            }
        } catch (JSONException ignored) {
            return "{\"mode\":\"generate_notes\",\"message\":\"\"}";
        }
        return root.toString();
    }

    @NonNull
    public static ChatResponse parseSuccessResponse(@Nullable String json) throws JSONException {
        if (json == null || json.trim().isEmpty()) {
            throw new JSONException("Empty response");
        }
        JSONObject root = new JSONObject(json);
        String reply = root.optString("reply", "").trim();
        if (reply.isEmpty()) {
            reply = "Here are your drafted cards.";
        }

        List<DraftCard> cards = new ArrayList<>();
        JSONArray cardsArr = root.optJSONArray("cards");
        if (cardsArr != null) {
            for (int i = 0; i < cardsArr.length(); i++) {
                JSONObject c = cardsArr.optJSONObject(i);
                if (c == null) continue;
                String title = c.optString("title", "").trim();
                if (title.isEmpty()) continue;
                String notes = c.optString("notes", "").trim();
                String suggestedSubject = c.optString("suggestedSubject", "").trim();
                cards.add(new DraftCard(title, notes, suggestedSubject, false));
            }
        }

        JSONObject meta = root.optJSONObject("meta");
        String model = meta != null ? meta.optString("model", "") : "";
        int remainingDay = meta != null ? meta.optInt("remainingDay", -1) : -1;
        return new ChatResponse(reply, cards, model, remainingDay);
    }

    @NonNull
    public static String parseErrorMessage(int httpStatus, @Nullable String responseBody) {
        if (responseBody != null && !responseBody.trim().isEmpty()) {
            try {
                JSONObject root = new JSONObject(responseBody);
                JSONObject err = root.optJSONObject("error");
                if (err != null) {
                    String msg = err.optString("message", "").trim();
                    if (!msg.isEmpty()) {
                        return msg;
                    }
                }
            } catch (JSONException ignored) {
                // Fall back to status-based message
            }
        }
        if (httpStatus == 401 || httpStatus == 403) {
            return "Sign-in verification failed. Try signing out and back in with your verified Google account.";
        }
        if (httpStatus == 429) {
            return "Card #00 is busy right now. Please wait a moment and try again.";
        }
        if (httpStatus == 503) {
            return "Card #00 is temporarily paused. Please try again later.";
        }
        return "Card #00 couldn't respond right now (HTTP " + httpStatus + ").";
    }

    @NonNull
    private static String readStream(@Nullable InputStream stream) throws IOException {
        if (stream == null) return "";
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
