package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GeminiEmailClassifier implements EmailClassifier {
    private static final Logger log = LoggerFactory.getLogger(GeminiEmailClassifier.class);
    private static final int BATCH_SIZE = 20;

    private final GeminiClientService geminiClientService;
    private final ObjectMapper objectMapper;

    public GeminiEmailClassifier(GeminiClientService geminiClientService, ObjectMapper objectMapper) {
        this.geminiClientService = geminiClientService;
        this.objectMapper = objectMapper;
    }

    @Override
    public Map<String, Object> classifyAndExtract(TrackerTable tracker, GmailService.EmailMessage email, String geminiApiKey) {
        return classifyBatch(tracker, List.of(email), geminiApiKey).getOrDefault(email.messageId(), null);
    }

    public Map<String, Map<String, Object>> classifyBatch(TrackerTable tracker, List<GmailService.EmailMessage> emails, String geminiApiKey) {
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        if (emails == null || emails.isEmpty()) return out;

        List<List<GmailService.EmailMessage>> batches = partition(emails, BATCH_SIZE);
        for (int i = 0; i < batches.size(); i++) {
            List<GmailService.EmailMessage> batch = batches.get(i);
            Map<String, Map<String, Object>> batchResult = classifyBatchOnceWithRetry(tracker, batch, geminiApiKey);
            out.putAll(batchResult);
            if (i < batches.size() - 1) {
                pauseBetweenBatches();
            }
        }
        return out;
    }

    private Map<String, Map<String, Object>> classifyBatchOnceWithRetry(TrackerTable tracker, List<GmailService.EmailMessage> batch, String geminiApiKey) {
        try {
            return classifyBatchOnce(tracker, batch, geminiApiKey);
        } catch (RuntimeException e) {
            if (isRateLimit(e)) {
                log.warn("Gemini rate-limited (429) for tracker {} batchSize={}; pausing 2s then retrying once", tracker.getId(), batch.size());
                pauseBetweenBatches();
                try {
                    return classifyBatchOnce(tracker, batch, geminiApiKey);
                } catch (RuntimeException retryErr) {
                    throw retryErr;
                }
            }
            if (isServiceUnavailable(e)) {
                log.warn("Gemini unavailable (503) for tracker {} batchSize={}; pausing 3s then retrying once", tracker.getId(), batch.size());
                pauseForServiceUnavailable();
                try {
                    return classifyBatchOnce(tracker, batch, geminiApiKey);
                } catch (RuntimeException retryErr) {
                    throw retryErr;
                }
            }
            throw e;
        }
    }

    private Map<String, Map<String, Object>> classifyBatchOnce(TrackerTable tracker, List<GmailService.EmailMessage> batch, String geminiApiKey) {
        String system = "You classify emails against a single user-defined tracker. " +
                "Return ONLY JSON with shape: {\"results\":[{\"emailId\":string,\"match\":boolean,\"data\":{<columnName>:<string>,...}}]}. " +
                "Rules: return one result per input emailId. match=true only if the email clearly belongs to this tracker. " +
                "data must contain EVERY column key exactly as provided. Use empty string when unknown. Keep values concise. No markdown.";

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Tracker name: ").append(safe(tracker.getName())).append("\n");
        userPrompt.append("Tracker description: ").append(safe(tracker.getDescription())).append("\n");
        userPrompt.append("Tracker fallback keywords: ").append(safe(tracker.getFallbackKeywords())).append("\n");
        userPrompt.append("Columns (return these exact keys): ").append(String.join(", ", tracker.getColumns())).append("\n");
        userPrompt.append("Emails (classify each):\n");
        for (int i = 0; i < batch.size(); i++) {
            GmailService.EmailMessage email = batch.get(i);
            userPrompt.append("[").append(i + 1).append("]\n");
            userPrompt.append("emailId: ").append(safe(email.messageId())).append("\n");
            userPrompt.append("From: ").append(safe(email.from())).append("\n");
            userPrompt.append("Subject: ").append(safe(email.subject())).append("\n");
            userPrompt.append("Snippet: ").append(safe(email.snippet())).append("\n");
            userPrompt.append("Mail link: ").append(safe(email.mailLink())).append("\n");
            userPrompt.append("Received at: ").append(email.receivedAt() != null ? email.receivedAt().toString() : "").append("\n");
        }

        try {
            String raw = geminiClientService.classifyAndExtract(geminiApiKey, system, userPrompt.toString());
            String json = extractJson(raw);
            JsonNode root = objectMapper.readTree(json);
            JsonNode results = root.isArray() ? root : root.path("results");
            Map<String, JsonNode> byId = new LinkedHashMap<>();
            if (results.isArray()) {
                for (JsonNode item : results) {
                    String id = item.path("emailId").asText("");
                    if (!id.isBlank()) byId.put(id, item);
                }
            }

            Map<String, Map<String, Object>> out = new LinkedHashMap<>();
            for (GmailService.EmailMessage email : batch) {
                JsonNode item = byId.get(email.messageId());
                if (item == null || !item.isObject()) continue;
                boolean match = item.path("match").asBoolean(false);
                if (!match) continue;
                JsonNode dataNode = item.path("data");
                Map<String, Object> data = new LinkedHashMap<>();
                if (dataNode.isObject()) {
                    Map<String, Object> rawMap = objectMapper.convertValue(dataNode, new TypeReference<Map<String, Object>>() {});
                    for (String col : tracker.getColumns()) {
                        Object v = rawMap.get(col);
                        data.put(col, v == null ? "" : String.valueOf(v));
                    }
                } else {
                    for (String col : tracker.getColumns()) data.put(col, "");
                }
                for (String col : tracker.getColumns()) {
                    String lc = col.toLowerCase();
                    if ((lc.contains("link") || lc.contains("url")) && String.valueOf(data.get(col)).isBlank()) {
                        data.put(col, safe(email.mailLink()));
                    }
                }
                out.put(email.messageId(), data);
            }
            return out;
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("Gemini batch classification failed for tracker {} batchSize={}: {}", tracker.getId(), batch.size(), msg);
            throw new RuntimeException("Gemini classification failed: " + msg, e);
        }
    }

    @Override
    public String name() { return "gemini"; }

    private void pauseBetweenBatches() {
        try {
            Thread.sleep(2000);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private void pauseForServiceUnavailable() {
        try {
            Thread.sleep(3000);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean isRateLimit(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof RestClientResponseException r && r.getStatusCode().value() == 429) return true;
            String msg = cur.getMessage();
            if (msg != null && (msg.contains("HTTP 429") || msg.toLowerCase().contains("rate limit"))) return true;
            cur = cur.getCause();
        }
        return false;
    }

    private boolean isServiceUnavailable(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof RestClientResponseException r && r.getStatusCode().value() == 503) return true;
            String msg = cur.getMessage();
            if (msg != null && (msg.contains("HTTP 503") || msg.toLowerCase().contains("service unavailable") || msg.toLowerCase().contains("high demand"))) return true;
            cur = cur.getCause();
        }
        return false;
    }

    private List<List<GmailService.EmailMessage>> partition(List<GmailService.EmailMessage> items, int size) {
        List<List<GmailService.EmailMessage>> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i += size) {
            out.add(items.subList(i, Math.min(i + size, items.size())));
        }
        return out;
    }

    private String safe(String s) { return s == null ? "" : s; }

    private String extractJson(String raw) {
        if (raw == null) return "{}";
        String t = raw.trim();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```(?:json)?\\s*", "");
            t = t.replaceFirst("\\s*```$", "");
            t = t.trim();
        }
        int firstObj = t.indexOf('{');
        int firstArr = t.indexOf('[');
        int first;
        char open;
        char close;
        if (firstArr >= 0 && (firstObj < 0 || firstArr < firstObj)) {
            first = firstArr; open = '['; close = ']';
        } else {
            first = firstObj; open = '{'; close = '}';
        }
        if (first < 0) return t;
        int depth = 0;
        for (int i = first; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == open) depth++;
            else if (c == close) {
                depth--;
                if (depth == 0) return t.substring(first, i + 1);
            }
        }
        return t.substring(first);
    }
}
