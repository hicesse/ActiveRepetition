package com.hicesse.activerepetition;

import com.hicesse.activerepetition.ai.ArchivistApiClient;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ai.ChatMessage;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArchivistConfigAndApiTest {

    private static final String DEFAULT_URL = "https://active-repetition-card00.activerepetition.workers.dev";

    @Test
    public void proxyUrlSanitizerAcceptsCustomHttpsDomainAndWorkersDev() {
        assertEquals(
                "https://ai.mydomain.com",
                ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("  https://AI.MyDomain.com/  ")
        );
        assertEquals(
                "https://api.mydomain.com/card00",
                ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("https://api.mydomain.com/card00///")
        );
        assertEquals(
                DEFAULT_URL,
                ArchivistConfigPreferences.resolveProxyBaseUrl("", DEFAULT_URL)
        );
        assertEquals(
                "https://card00.customdomain.id",
                ArchivistConfigPreferences.resolveProxyBaseUrl("https://card00.customdomain.id/", DEFAULT_URL)
        );
    }

    @Test
    public void proxyUrlSanitizerRejectsInsecureOrMalformedUrls() {
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("http://ai.mydomain.com"));
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("https://localhost:8787"));
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("https://127.0.0.1/v1"));
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("https://user:pass@evil.com"));
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("https://ai.mydomain.com?x=1"));
        assertEquals("", ArchivistConfigPreferences.sanitizeProxyUrlOrEmpty("not a url"));

        // Invalid override safely falls back to compiled default
        assertEquals(
                DEFAULT_URL,
                ArchivistConfigPreferences.resolveProxyBaseUrl("http://insecure.example.com", DEFAULT_URL)
        );
    }

    @Test
    public void buildRequestJsonCapsHistoryAndIncludesContextSnapshot() throws Exception {
        List<ChatMessage> history = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            history.add(new ChatMessage(
                    "m" + i,
                    i % 2 == 0 ? ChatMessage.ROLE_USER : ChatMessage.ROLE_ASSISTANT,
                    "Turn " + i,
                    1000L + i,
                    Collections.emptyList()
            ));
        }

        StudyContextSnapshot snapshot = new StudyContextSnapshot(
                "subject_tasks",
                "sub_1",
                "Computer Networks",
                Arrays.asList("Computer Networks", "Operating Systems"),
                3,
                1,
                25,
                5,
                Collections.singletonList("TCP 3-way handshake")
        );

        String jsonStr = ArchivistApiClient.buildRequestJson("Draft 2 cards", history, snapshot);
        JSONObject root = new JSONObject(jsonStr);
        assertEquals("Draft 2 cards", root.getString("message"));

        JSONArray histArr = root.getJSONArray("history");
        assertEquals(ArchivistApiClient.MAX_HISTORY_TURNS, histArr.length());
        assertEquals("Turn 4", histArr.getJSONObject(0).getString("text"));
        assertEquals("Turn 11", histArr.getJSONObject(7).getString("text"));

        JSONObject ctx = root.getJSONObject("context");
        assertEquals("Computer Networks", ctx.getString("activeSubject"));
        assertEquals(3, ctx.getInt("dueTodayCount"));
        assertEquals(5, ctx.getInt("streakDays"));
    }

    @Test
    public void parseSuccessResponseExtractsReplyCardsAndMeta() throws Exception {
        String body = "{"
                + "\"reply\":\"Ini 2 kartu untukmu.\","
                + "\"cards\":["
                + "  {\"title\":\"What is DNS?\",\"notes\":\"Translates domains to IP addresses.\",\"suggestedSubject\":\"Computer Networks\"},"
                + "  {\"title\":\"\",\"notes\":\"Ignored empty title\",\"suggestedSubject\":\"Other\"},"
                + "  {\"title\":\"What is TCP?\",\"notes\":\"Reliable stream protocol.\",\"suggestedSubject\":\"Computer Networks\"}"
                + "],"
                + "\"meta\":{\"model\":\"gemini-2.5-flash-lite\",\"remainingDay\":39}"
                + "}";

        ArchivistApiClient.ChatResponse res = ArchivistApiClient.parseSuccessResponse(body);
        assertEquals("Ini 2 kartu untukmu.", res.getReply());
        assertEquals(2, res.getCards().size());
        assertEquals("What is DNS?", res.getCards().get(0).getTitle());
        assertEquals("Computer Networks", res.getCards().get(0).getSuggestedSubject());
        assertEquals("gemini-2.5-flash-lite", res.getModel());
        assertEquals(39, res.getRemainingDay());
    }

    @Test
    public void parseErrorMessageReadsServerErrorOrFallsBackByStatus() {
        String serverJson = "{\"error\":{\"code\":\"rate_limited\",\"message\":\"Daily Card #00 message limit reached.\"}}";
        assertEquals(
                "Daily Card #00 message limit reached.",
                ArchivistApiClient.parseErrorMessage(429, serverJson)
        );
        assertTrue(ArchivistApiClient.parseErrorMessage(429, "plain text").toLowerCase().contains("busy"));
        assertTrue(ArchivistApiClient.parseErrorMessage(503, "").toLowerCase().contains("paused"));
    }

    @Test
    public void buildNotesOrImageRequestJsonIncludesOptionalImagePayload() throws Exception {
        String plainJson = ArchivistApiClient.buildNotesOrImageRequestJson(
                "Some notes about TCP", null, null, 7, "Networks", null);
        JSONObject plainObj = new JSONObject(plainJson);
        assertEquals(ArchivistApiClient.MODE_GENERATE_NOTES, plainObj.getString("mode"));
        assertFalse(plainObj.has("imageBase64"));

        String photoJson = ArchivistApiClient.buildNotesOrImageRequestJson(
                "", "/9j/4AAQ", "image/jpeg", 20, "Biology", null);
        JSONObject photoObj = new JSONObject(photoJson);
        assertEquals("/9j/4AAQ", photoObj.getString("imageBase64"));
        assertEquals("image/jpeg", photoObj.getString("imageMimeType"));
        assertEquals(15, photoObj.getInt("targetCardCount"));
        assertEquals("Biology", photoObj.getString("targetSubject"));
    }
}
