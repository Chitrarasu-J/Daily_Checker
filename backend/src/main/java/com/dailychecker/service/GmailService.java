package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GmailService {
    private static final String BASE = "https://gmail.googleapis.com/gmail/v1/users/me";
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GmailService(RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public List<EmailMessage> fetchRecentMessages(String accessToken) {
        List<EmailMessage> result = new ArrayList<>();
        String listUri = BASE + "/messages?q=newer_than:3d%20-label:spam%20-label:trash&maxResults=50";
        String nextPageToken = null;
        int pages = 0;
        try {
            do {
                String uri = nextPageToken == null ? listUri : listUri + "&pageToken=" + nextPageToken;
                String listBody = restClient.get().uri(uri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve().body(String.class);
                JsonNode listJson = objectMapper.readTree(safeJson(listBody));
                JsonNode messages = listJson.path("messages");
                if (messages.isArray()) {
                    for (JsonNode m : messages) {
                        String id = m.path("id").asText(null);
                        if (id == null) continue;
                        EmailMessage msg = fetchMessage(accessToken, id);
                        if (msg != null) result.add(msg);
                    }
                }
                nextPageToken = listJson.hasNonNull("nextPageToken") ? listJson.get("nextPageToken").asText() : null;
                pages++;
            } while (nextPageToken != null && pages < 3);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to fetch Gmail messages: " + e.getMessage(), e);
        }
        return result;
    }

    private EmailMessage fetchMessage(String accessToken, String id) {
        try {
            String body = restClient.get()
                    .uri(BASE + "/messages/{id}?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(safeJson(body));
            String messageId = root.path("id").asText("");
            String threadId = root.path("threadId").asText("");
            String snippet = root.path("snippet").asText("");
            String from = "";
            String subject = "";
            for (JsonNode h : root.path("payload").path("headers")) {
                String name = h.path("name").asText("");
                if ("From".equalsIgnoreCase(name)) from = h.path("value").asText("");
                if ("Subject".equalsIgnoreCase(name)) subject = h.path("value").asText("");
            }
            Instant receivedAt = parseDate(root.path("internalDate").asText(null));
            String mailLink = "https://mail.google.com/mail/u/0/#all/" + threadId;
            return new EmailMessage(messageId, threadId, from, subject, snippet, mailLink, receivedAt);
        } catch (Exception e) {
            return null;
        }
    }

    private Instant parseDate(String internalDateMs) {
        try {
            if (internalDateMs != null && !internalDateMs.isBlank()) {
                return Instant.ofEpochMilli(Long.parseLong(internalDateMs));
            }
        } catch (Exception ignored) { }
        return Instant.now();
    }

    private String safeJson(String body) { return body == null ? "{}" : body; }

    public record EmailMessage(String messageId, String threadId, String from, String subject, String snippet,
                               String mailLink, Instant receivedAt) { }
}
