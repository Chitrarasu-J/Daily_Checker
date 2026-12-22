package com.dailychecker.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dailychecker.entity.TrackerTable;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RuleBasedEmailClassifierTest {
    private final RuleBasedEmailClassifier classifier = new RuleBasedEmailClassifier();

    private TrackerTable tracker(String keywords, String... columns) {
        TrackerTable tracker = new TrackerTable();
        tracker.setName("Job Alerts");
        tracker.setFallbackKeywords(keywords);
        tracker.setColumns(List.of(columns));
        return tracker;
    }

    private GmailService.EmailMessage email(String from, String subject, String snippet) {
        return new GmailService.EmailMessage(
                "msg-1",
                "thread-1",
                from,
                subject,
                snippet,
                "https://mail.google.com/mail/u/0/#all/thread-1",
                Instant.parse("2026-12-22T09:30:00Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"kodnest", "naukri", "indeed"})
    void matchesFallbackKeywords(String keyword) {
        TrackerTable tracker = tracker("kodnest, naukri, indeed", "JobDetails", "applyLink");
        GmailService.EmailMessage email = email(
                "\"Alerts\" <alerts@example.com>",
                "New opportunity from " + keyword,
                "Explore roles and apply today.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        assertTrue(data.get("JobDetails").toString().toLowerCase().contains(keyword));
    }

    @Test
    void fillsCustomDetailsColumnsWithReadableSubjectAndSender() {
        TrackerTable tracker = tracker("kodnest", "JobDetails", "Details", "Summary");
        GmailService.EmailMessage email = email(
                "\"Kodnest Jobs\" <jobs@kodnest.com>",
                "Java Developer Opening - Hybrid",
                "Apply now for the Java Developer role with our partner teams.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        for (String column : List.of("JobDetails", "Details", "Summary")) {
            String value = String.valueOf(data.get(column));
            assertFalse(value.isBlank(), column + " should not be blank");
            assertTrue(value.contains("Java Developer Opening - Hybrid"));
            assertTrue(value.contains("Kodnest Jobs"));
        }
    }

    @Test
    void fillsFirstUnmatchedTextColumnWhenOnlyCustomNameIsUsed() {
        TrackerTable tracker = tracker("indeed", "PositionInfo", "ExtraField");
        GmailService.EmailMessage email = email(
                "\"Indeed\" <noreply@indeed.com>",
                "Backend Engineer at Example Corp",
                "View this job and apply.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        assertTrue(String.valueOf(data.get("PositionInfo")).contains("Backend Engineer at Example Corp"));
        assertEquals("", data.get("ExtraField"));
    }

    @Test
    void extractsBestHttpUrlIntoApplyLink() {
        TrackerTable tracker = tracker("naukri", "applyLink", "JobDetails");
        GmailService.EmailMessage email = email(
                "\"Naukri\" <alerts@naukri.com>",
                "Senior Java Developer",
                "Click https://www.naukri.com/job-listings/java-dev-123?src=alert. to apply.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        assertEquals("https://www.naukri.com/job-listings/java-dev-123?src=alert", data.get("applyLink"));
        assertFalse(String.valueOf(data.get("JobDetails")).isBlank());
    }

    @Test
    void fallsBackToMailLinkWhenSnippetHasNoUrl() {
        TrackerTable tracker = tracker("kodnest", "url", "Details");
        GmailService.EmailMessage email = email(
                "\"Kodnest\" <careers@kodnest.com>",
                "New batch enrollment open",
                "No link in this snippet.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        assertEquals(email.mailLink(), data.get("url"));
    }

    @Test
    void populatesDateColumnWithReceivedAt() {
        TrackerTable tracker = tracker("indeed", "Date", "JobDetails");
        GmailService.EmailMessage email = email(
                "\"Indeed\" <noreply@indeed.com>",
                "Product Engineer",
                "Apply today.");

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        assertEquals("2026-12-22T09:30:00Z", data.get("Date"));
    }

    @Test
    void returnsNullWhenNoKeywordMatches() {
        TrackerTable tracker = tracker("kodnest, naukri, indeed", "JobDetails", "applyLink");
        GmailService.EmailMessage email = email(
                "\"Newsletter\" <news@example.com>",
                "Your weekly digest",
                "No job alerts here.");

        assertNull(classifier.classifyAndExtract(tracker, email, null));
    }

    @Test
    void usesSnippetPreviewWhenSubjectIsEmpty() {
        TrackerTable tracker = tracker("naukri", "Details");
        String longSnippet = "naukri ".repeat(40);
        GmailService.EmailMessage email = email(
                "\"Naukri\" <alerts@naukri.com>",
                "",
                longSnippet);

        Map<String, Object> data = classifier.classifyAndExtract(tracker, email, null);

        assertNotNull(data);
        String value = String.valueOf(data.get("Details"));
        assertFalse(value.isBlank());
        assertTrue(value.length() <= 141, "snippet preview should be truncated to about 140 chars");
    }
}
