package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedEmailClassifier implements EmailClassifier {
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s\"'<>]+", Pattern.CASE_INSENSITIVE);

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
        boolean detailsFilled = false;
        for (String col : tracker.getColumns()) {
            String c = col.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (isUrlColumn(c)) {
                data.put(col, extractBestUrl(email));
            } else if (c.contains("time") || c.contains("date")) {
                data.put(col, email.receivedAt() != null ? email.receivedAt().toString() : "");
            } else if (c.contains("from") || c.contains("platform") || c.contains("sender") || c.contains("company")) {
                data.put(col, extractSenderName(email.from()));
            } else if (c.contains("subject") || c.contains("role") || c.contains("title") || c.contains("position")
                    || c.contains("snippet") || c.contains("summary") || c.contains("description") || c.contains("detail") || c.contains("jobdetail")) {
                data.put(col, buildDetails(email));
                detailsFilled = true;
            } else if (!detailsFilled) {
                // Unmatched first non-URL text column: give it a readable summary instead of empty.
                data.put(col, buildDetails(email));
                detailsFilled = true;
            } else {
                data.put(col, "");
            }
        }
        return data;
    }

    @Override
    public String name() { return "rule-based"; }

    private boolean isUrlColumn(String normalized) {
        return normalized.contains("link") || normalized.contains("url") || normalized.contains("apply");
    }

    private String buildDetails(GmailService.EmailMessage email) {
        String subject = safe(email.subject()).trim();
        String sender = extractSenderName(email.from());
        String snippet = cleanWhitespace(safe(email.snippet()));
        if (!subject.isBlank()) {
            String base = subject;
            if (!sender.isBlank()) base = subject + " — " + sender;
            return truncate(base, 160);
        }
        if (!snippet.isBlank()) return truncate(snippet, 140);
        if (!sender.isBlank()) return sender;
        return "";
    }

    private String extractBestUrl(GmailService.EmailMessage email) {
        String snippet = safe(email.snippet());
        String subject = safe(email.subject());
        String candidate = firstUrl(snippet);
        if (candidate == null) candidate = firstUrl(subject);
        if (candidate != null) return cleanUrl(candidate);
        String mailLink = safe(email.mailLink()).trim();
        return mailLink;
    }

    private String firstUrl(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher m = URL_PATTERN.matcher(text);
        if (m.find()) return m.group();
        return null;
    }

    private String cleanUrl(String url) {
        String u = url.trim();
        // trim common trailing punctuation from extracted URLs
        while (u.length() > 0 && ".,);]>\"'".indexOf(u.charAt(u.length() - 1)) >= 0) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        String t = cleanWhitespace(s);
        if (t.length() <= max) return t;
        return t.substring(0, Math.max(0, max - 1)).trim() + "…";
    }

    private String cleanWhitespace(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", " ").trim();
    }

    private String safe(String s) { return s == null ? "" : s; }

    private String extractSenderName(String from) {
        if (from == null) return "";
        int idx = from.indexOf('<');
        if (idx > 0) return from.substring(0, idx).replace("\"", "").trim();
        return from.trim();
    }
}
