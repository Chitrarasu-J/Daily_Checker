package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class GeminiEmailClassifier implements EmailClassifier {
    private static final Logger log = LoggerFactory.getLogger(GeminiEmailClassifier.class);

    private final GeminiClientService geminiClientService;
    private final ObjectMapper objectMapper;

    public GeminiEmailClassifier(GeminiClientService geminiClientService, ObjectMapper objectMapper) {
        this.geminiClientService = geminiClientService;
        this.objectMapper = objectMapper;
    }

    @Override
    public Map<String, Object> classifyAndExtract(TrackerTable tracker, GmailService.EmailMessage email, String geminiApiKey) {
        String system = "You classify an email against a single user-defined tracker. " +
                "Return ONLY JSON with shape: {\"match\": boolean, \"data\": {<columnName>: <string>, ...}}. " +
                "Rules: match=true only if the email clearly belongs to this tracker. " +
                "data must contain EVERY column key exactly as provided. " +
                "Use empty string when unknown. Keep values concise. No markdown.";

        String userPrompt = "Tracker name: " + safe(tracker.getName()) + "\n" +
                "Tracker description: " + safe(tracker.getDescription()) + "\n" +
                "Tracker fallback keywords: " + safe(tracker.getFallbackKeywords()) + "\n" +
                "Columns (return these exact keys): " + String.join(", ", tracker.getColumns()) + "\n\n" +
                "Email:\n" +
                "From: " + safe(email.from()) + "\n" +
                "Subject: " + safe(email.subject()) + "\n" +
                "Snippet: " + safe(email.snippet()) + "\n" +
                "Mail link: " + safe(email.mailLink()) + "\n" +
                "Received at: " + (email.receivedAt() != null ? email.receivedAt().toString() : "");

        try {
            String raw = geminiClientService.classifyAndExtract(geminiApiKey, system, userPrompt);
            String json = extractJson(raw);
            JsonNode root = objectMapper.readTree(json);
            JsonNode matchNode = root.get("match");
            boolean match = matchNode != null && !matchNode.isNull() && matchNode.asBoolean(false);
            if (!match) {
                return null;
            }
            if (root.has("tableId") && !matchesTrackerId(root.get("tableId"), tracker.getId())) {
                return null;
            }
            JsonNode dataNode = root.path("data");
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
            return data;
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("Gemini classification failed for tracker {}: {}", tracker.getId(), msg);
            throw new RuntimeException("Gemini classification failed: " + msg, e);
        }
    }

    @Override
    public String name() { return "gemini"; }

    private String safe(String s) { return s == null ? "" : s; }

    private boolean matchesTrackerId(JsonNode node, Long trackerId) {
        if (node == null || node.isNull() || trackerId == null) return true;
        if (node.isNumber()) return node.asLong() == trackerId;
        if (node.isTextual()) {
            String value = node.asText("").trim();
            if (value.isEmpty()) return true;
            try {
                return Long.parseLong(value) == trackerId;
            } catch (NumberFormatException ignored) {
                return trackerId.toString().equals(value);
            }
        }
        return true;
    }

    private String extractJson(String raw) {
        if (raw == null) return "{}";
        String t = raw.trim();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```(?:json)?\\s*", "");
            t = t.replaceFirst("\\s*```$", "");
            t = t.trim();
        }
        int first = t.indexOf('{');
        int last = t.lastIndexOf('}');
        if (first >= 0 && last > first) {
            return t.substring(first, last + 1);
        }
        return t;
    }
}
