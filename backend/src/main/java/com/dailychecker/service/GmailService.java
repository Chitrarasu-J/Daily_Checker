package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class GmailService {
    private static final Logger log = LoggerFactory.getLogger(GmailService.class);
    private static final String BASE = "https://gmail.googleapis.com/gmail/v1/users/me";
    private static final String LIST_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages";
    private static final String LIST_QUERY = "newer_than:7d -in:spam -in:trash";
    private static final int MAX_RESULTS = 90;
    private static final int MAX_TOTAL_MESSAGES = 90;
    private static final int MESSAGE_FETCH_PARALLELISM = 5;
    public static final String INSUFFICIENT_PERMISSIONS_HINT =
            "Gmail read permission was not granted. Please sign out, remove Daily Checker at myaccount.google.com/permissions, sign in again, and check the 'View your email messages and settings' box.";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GmailService(RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public GmailFetchResult fetchRecentMessages(String accessToken) {
        List<EmailMessage> result = new ArrayList<>();
        String nextPageToken = null;
        int pages = 0;
        Integer lastResultSizeEstimate = null;
        int listedCount = 0;
        int messageFetchFailures = 0;
        // Capture token once before spawning parallel workers so a refresh/expiry decision is made once by caller,
        // and workers never trigger token refresh independently.
        final String tokenForFetch = accessToken;
        ExecutorService executor = Executors.newFixedThreadPool(MESSAGE_FETCH_PARALLELISM);
        try {
            do {
                String pageToken = nextPageToken;
                UriComponentsBuilder listUriBuilder = UriComponentsBuilder.fromHttpUrl(LIST_URL)
                        .queryParam("q", LIST_QUERY)
                        .queryParam("maxResults", MAX_RESULTS);
                if (pageToken != null && !pageToken.isBlank()) {
                    listUriBuilder.queryParam("pageToken", pageToken);
                }
                java.net.URI listUri = listUriBuilder.encode().build().toUri();
                String listBody = restClient.get()
                        .uri(listUri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenForFetch)
                        .retrieve()
                        .body(String.class);

                JsonNode listJson = objectMapper.readTree(safeJson(listBody));
                lastResultSizeEstimate = listJson.has("resultSizeEstimate") ? listJson.path("resultSizeEstimate").asInt() : null;
                JsonNode messages = listJson.path("messages");
                int pageCount = messages.isArray() ? messages.size() : 0;
                listedCount += pageCount;
                log.info("Gmail list page fetched: http=200 page={} pageMessageCount={} resultSizeEstimate={} nextPageTokenPresent={}",
                        pages + 1, pageCount, lastResultSizeEstimate, listJson.hasNonNull("nextPageToken"));

                if (messages.isArray()) {
                    List<String> ids = new ArrayList<>();
                    for (JsonNode m : messages) {
                        String id = m.path("id").asText(null);
                        if (id == null || id.isBlank()) continue;
                        ids.add(id);
                    }
                    List<CompletableFuture<EmailMessage>> futures = new ArrayList<>(ids.size());
                    for (String id : ids) {
                        futures.add(CompletableFuture.supplyAsync(() -> fetchMessage(tokenForFetch, id), executor));
                    }
                    for (CompletableFuture<EmailMessage> future : futures) {
                        try {
                            EmailMessage msg = future.join();
                            if (msg != null) {
                                result.add(msg);
                            } else {
                                messageFetchFailures++;
                            }
                        } catch (Exception e) {
                            messageFetchFailures++;
                            log.warn("Gmail message fetch failed during parallel join: reason={}", e.getClass().getSimpleName());
                        }
                    }
                }
                nextPageToken = listJson.hasNonNull("nextPageToken") ? listJson.get("nextPageToken").asText() : null;
                pages++;
            } while (nextPageToken != null && pages < 3 && result.size() < MAX_TOTAL_MESSAGES);
        } catch (RestClientResponseException e) {
            String body = safeBody(e.getResponseBodyAsString());
            log.warn("Gmail list request failed: httpStatus={} response={}", e.getStatusCode().value(), body);
            String message = isInsufficientPermissions(e.getStatusCode().value(), body)
                    ? INSUFFICIENT_PERMISSIONS_HINT
                    : "Gmail API error (HTTP " + e.getStatusCode().value() + "): " + body;
            throw new GmailApiException(e.getStatusCode().value(), message, e);
        } catch (GmailApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Gmail list request failed: reason={}", e.getMessage());
            throw new IllegalArgumentException("Failed to fetch Gmail messages: " + e.getMessage(), e);
        } finally {
            executor.shutdown();
        }

        if (result.size() > MAX_TOTAL_MESSAGES) {
            result = new ArrayList<>(result.subList(0, MAX_TOTAL_MESSAGES));
        }
        if (messageFetchFailures > 0) {
            log.warn("Gmail message fetch completed with partial failures: listed={} fetched={} failed={} cappedTo={}", listedCount, result.size(), messageFetchFailures, MAX_TOTAL_MESSAGES);
        }
        return new GmailFetchResult(result, lastResultSizeEstimate, listedCount, messageFetchFailures);
    }

    private EmailMessage fetchMessage(String accessToken, String id) {
        try {
            java.net.URI messageUri = UriComponentsBuilder.fromHttpUrl(BASE + "/messages/{id}")
                    .queryParam("format", "metadata")
                    .queryParam("metadataHeaders", "From", "Subject", "Date")
                    .buildAndExpand(id)
                    .encode()
                    .toUri();
            String body = restClient.get()
                    .uri(messageUri)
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
        } catch (RestClientResponseException e) {
            log.warn("Gmail message fetch failed: httpStatus={} messageId={}", e.getStatusCode().value(), id);
            return null;
        } catch (Exception e) {
            log.warn("Gmail message fetch failed: messageId={} reason={}", id, e.getMessage());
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

    private boolean isInsufficientPermissions(int statusCode, String body) {
        if (statusCode != 403 || body == null) return false;
        String lower = body.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("insufficientpermissions")
                || lower.contains("insufficient authentication scopes")
                || lower.contains("request had insufficient authentication scopes");
    }

    private String safeBody(String body) {
        if (body == null || body.isBlank()) return "empty response";
        String trimmed = body.replaceAll("\\s+", " ").trim();
        return trimmed.length() > 300 ? trimmed.substring(0, 300) + "..." : trimmed;
    }

    public record EmailMessage(String messageId, String threadId, String from, String subject, String snippet,
                               String mailLink, Instant receivedAt) { }

    public record GmailFetchResult(List<EmailMessage> messages, Integer resultSizeEstimate, int listedCount, int messageFetchFailures) { }

    public static class GmailApiException extends RuntimeException {
        private final int statusCode;
        public GmailApiException(int statusCode, String message, Throwable cause) {
            super(message, cause);
            this.statusCode = statusCode;
        }
        public int getStatusCode() { return statusCode; }
    }
}
