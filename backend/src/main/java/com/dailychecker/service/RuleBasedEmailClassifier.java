package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedEmailClassifier implements EmailClassifier {

    @Override
    public Map<String, Object> classifyAndExtract(TrackerTable tracker, GmailService.EmailMessage email, String geminiApiKey) {
        String haystack = ((safe(email.subject()) + " " + safe(email.snippet()) + " " + safe(email.from()))).toLowerCase(Locale.ROOT);
        String keywords = tracker.getFallbackKeywords();
        boolean match = false;
        if (keywords != null && !keywords.isBlank()) {
            for (String kw : keywords.split(",")) {
                String k = kw.trim().toLowerCase(Locale.ROOT);
                if (!k.isEmpty() && haystack.contains(k)) { match = true; break; }
            }
        } else {
            match = false;
        }
        if (!match) return null;

        Map<String, Object> data = new LinkedHashMap<>();
        for (String col : tracker.getColumns()) {
            String c = col.toLowerCase(Locale.ROOT);
            if (c.contains("link") || c.contains("url") || c.contains("apply")) {
                data.put(col, email.mailLink());
            } else if (c.contains("subject") || c.contains("role") || c.contains("title") || c.contains("position")) {
                data.put(col, safe(email.subject()));
            } else if (c.contains("from") || c.contains("platform") || c.contains("sender") || c.contains("company")) {
                data.put(col, extractSenderName(email.from()));
            } else if (c.contains("snippet") || c.contains("summary") || c.contains("description")) {
                data.put(col, safe(email.snippet()));
            } else if (c.contains("time") || c.contains("date")) {
                data.put(col, email.receivedAt() != null ? email.receivedAt().toString() : "");
            } else {
                data.put(col, "");
            }
        }
        return data;
    }

    @Override
    public String name() { return "rule-based"; }

    private String safe(String s) { return s == null ? "" : s; }

    private String extractSenderName(String from) {
        if (from == null) return "";
        int idx = from.indexOf('<');
        if (idx > 0) return from.substring(0, idx).replace("\"", "").trim();
        return from.trim();
    }
}
