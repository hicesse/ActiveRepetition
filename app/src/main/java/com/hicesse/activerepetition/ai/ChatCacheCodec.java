package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * JSON serializer/deserializer for local Card #00 chat history files.
 */
public final class ChatCacheCodec {
    private static final int SCHEMA_VERSION = 1;

    private ChatCacheCodec() {}

    @NonNull
    public static String encode(@NonNull List<ChatMessage> messages) {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            root.put("version", SCHEMA_VERSION);
            for (ChatMessage msg : messages) {
                if (msg == null) continue;
                JSONObject item = new JSONObject();
                item.put("id", msg.getId());
                item.put("role", msg.getRole());
                item.put("text", msg.getText());
                item.put("timestampMs", msg.getTimestampMs());

                JSONArray cardsArr = new JSONArray();
                for (DraftCard card : msg.getCards()) {
                    if (card == null) continue;
                    JSONObject c = new JSONObject();
                    c.put("title", card.getTitle());
                    c.put("notes", card.getNotes());
                    c.put("suggestedSubject", card.getSuggestedSubject());
                    c.put("saved", card.isSaved());
                    cardsArr.put(c);
                }
                item.put("cards", cardsArr);
                arr.put(item);
            }
            root.put("messages", arr);
        } catch (JSONException ignored) {
            return "{\"version\":1,\"messages\":[]}";
        }
        return root.toString();
    }

    @NonNull
    public static List<ChatMessage> decode(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("messages");
            if (arr == null) return new ArrayList<>();

            List<ChatMessage> result = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id", "");
                String role = item.optString("role", ChatMessage.ROLE_USER);
                String text = item.optString("text", "");
                long timestampMs = item.optLong("timestampMs", 0L);

                if (id.isEmpty() && text.isEmpty()) continue;

                List<DraftCard> cards = new ArrayList<>();
                JSONArray cardsArr = item.optJSONArray("cards");
                if (cardsArr != null) {
                    for (int j = 0; j < cardsArr.length(); j++) {
                        JSONObject c = cardsArr.optJSONObject(j);
                        if (c == null) continue;
                        String title = c.optString("title", "").trim();
                        if (title.isEmpty()) continue;
                        String notes = c.optString("notes", "");
                        String suggestedSubject = c.optString("suggestedSubject", "");
                        boolean saved = c.optBoolean("saved", false);
                        cards.add(new DraftCard(title, notes, suggestedSubject, saved));
                    }
                }

                result.add(new ChatMessage(
                        id.isEmpty() ? ("msg_" + i) : id,
                        role,
                        text,
                        timestampMs,
                        cards
                ));
            }
            return result;
        } catch (JSONException ignored) {
            return new ArrayList<>(Collections.emptyList());
        }
    }
}
