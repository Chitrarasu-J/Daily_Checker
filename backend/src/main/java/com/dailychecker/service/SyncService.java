package com.dailychecker.service;

import com.dailychecker.dto.SyncResultDto;
import com.dailychecker.entity.EmailEntry;
import com.dailychecker.entity.TrackerTable;
import com.dailychecker.entity.User;
import com.dailychecker.repository.EmailEntryRepository;
import com.dailychecker.repository.TrackerTableRepository;
import com.dailychecker.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SyncService {
    private static final Logger log = LoggerFactory.getLogger(SyncService.class);

    private final GmailService gmailService;
    private final ClassifierFactory classifierFactory;
    private final TrackerTableRepository trackerTableRepository;
    private final EmailEntryRepository emailEntryRepository;
    private final UserRepository userRepository;
    private final OAuth2AuthorizedClientService authorizedClientService;
    private final GoogleTokenService googleTokenService;
    private final ObjectMapper objectMapper;

    public SyncService(GmailService gmailService, ClassifierFactory classifierFactory,
                       TrackerTableRepository trackerTableRepository, EmailEntryRepository emailEntryRepository,
                       UserRepository userRepository, OAuth2AuthorizedClientService authorizedClientService,
                       GoogleTokenService googleTokenService, ObjectMapper objectMapper) {
        this.gmailService = gmailService;
        this.classifierFactory = classifierFactory;
        this.trackerTableRepository = trackerTableRepository;
        this.emailEntryRepository = emailEntryRepository;
        this.userRepository = userRepository;
        this.authorizedClientService = authorizedClientService;
        this.googleTokenService = googleTokenService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public SyncResultDto syncNow(User user) {
        String accessToken = resolveAccessToken(user);
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("Gmail is not connected. Please sign in with Google again.");
        }

        List<TrackerTable> trackers = trackerTableRepository.findAllByUserIdOrderByCreatedAtAsc(user.getId());
        EmailClassifier configured = classifierFactory.getClassifier(user);
        String classifierUsed = configured.name().toUpperCase();
        if (trackers.isEmpty()) {
            return new SyncResultDto(0, classifierUsed, 0, 0, 0, "No trackers configured.", null,
                    "Fetched 0 emails. No trackers configured.");
        }

        List<GmailService.EmailMessage> messages = gmailService.fetchRecentMessages(accessToken);
        int rawMatches = 0;
        int entriesSaved = 0;
        int skippedDuplicates = 0;
        String warning = null;
        String error = null;

        for (GmailService.EmailMessage msg : messages) {
            for (TrackerTable tracker : trackers) {
                if (emailEntryRepository.existsByTrackerTableIdAndEmailMessageId(tracker.getId(), msg.messageId())) {
                    skippedDuplicates++;
                    continue;
                }
                Map<String, Object> data = null;
                try {
                    data = configured.classifyAndExtract(tracker, msg, user.getGeminiApiKey());
                } catch (Exception e) {
                    String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    log.warn("Classifier failed for user {} tracker {}: {}", user.getId(), tracker.getId(), reason);
                    if ("gemini".equals(configured.name())) {
                        try {
                            data = classifierFactory.getRuleBased().classifyAndExtract(tracker, msg, null);
                            classifierUsed = "RULE_BASED";
                            warning = "Gemini classification failed; used rule-based fallback. " + reason;
                        } catch (Exception fallbackError) {
                            error = "Classifier failed: " + reason;
                        }
                    } else {
                        error = "Classifier failed: " + reason;
                    }
                }
                if (data == null) continue;
                rawMatches++;
                EmailEntry entry = new EmailEntry();
                entry.setTrackerTable(tracker);
                entry.setUser(user);
                entry.setEmailMessageId(msg.messageId());
                entry.setThreadId(msg.threadId());
                entry.setFromAddress(msg.from());
                entry.setSubject(msg.subject());
                entry.setSnippet(msg.snippet());
                entry.setMailLink(msg.mailLink());
                entry.setReceivedAt(msg.receivedAt());
                try {
                    entry.setExtractedDataJson(objectMapper.writeValueAsString(data));
                } catch (Exception e) {
                    entry.setExtractedDataJson("{}");
                }
                emailEntryRepository.save(entry);
                entriesSaved++;
            }
        }

        user.setLastSyncDate(LocalDate.now(ZoneId.of(user.getTimezone())).toString());
        userRepository.save(user);
        log.info("Sync summary userId={} fetched={} classifiedMatches={} saved={} skippedDuplicates={} classifier={}",
                user.getId(), messages.size(), rawMatches, entriesSaved, skippedDuplicates, classifierUsed);
        String message = "Fetched " + messages.size() + " emails → Saved " + entriesSaved + " entries using " + classifierUsed
                + (skippedDuplicates > 0 ? " (" + skippedDuplicates + " duplicates skipped)" : "")
                + ".";
        return new SyncResultDto(messages.size(), classifierUsed, rawMatches, entriesSaved, skippedDuplicates, warning, error, message);
    }

    private String resolveAccessToken(User user) {
        try {
            OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient("google", user.getGoogleSub());
            if (client != null && client.getAccessToken() != null) {
                OAuth2AccessToken token = client.getAccessToken();
                if (token.getExpiresAt() == null || token.getExpiresAt().isAfter(java.time.Instant.now().plusSeconds(60))) {
                    return token.getTokenValue();
                }
            }
        } catch (Exception ignored) { }

        if (user.getGoogleRefreshToken() != null && !user.getGoogleRefreshToken().isBlank()) {
            return googleTokenService.refreshAccessToken(user.getGoogleRefreshToken());
        }
        return null;
    }
}
