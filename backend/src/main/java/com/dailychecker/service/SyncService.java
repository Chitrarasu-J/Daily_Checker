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
        List<TrackerTable> trackers = trackerTableRepository.findAllByUserIdOrderByCreatedAtAsc(user.getId());
        EmailClassifier configured = classifierFactory.getClassifier(user);
        String classifierUsed = configured.name().toUpperCase();
        if (trackers.isEmpty()) {
            return new SyncResultDto(0, classifierUsed, 0, 0, 0, "No trackers configured.", null,
                    "Fetched 0 emails. No trackers configured.");
        }

        TokenResolution token = resolveAccessToken(user);
        if (token == null || token.accessToken() == null || token.accessToken().isBlank()) {
            throw new IllegalArgumentException("Gmail is not connected. Please sign in with Google again.");
        }

        GmailService.GmailFetchResult fetchResult;
        boolean retriedAfterRefresh = false;
        try {
            fetchResult = gmailService.fetchRecentMessages(token.accessToken());
        } catch (GmailService.GmailApiException e) {
            if ((e.getStatusCode() == 401 || e.getStatusCode() == 403) && canRefresh(user)) {
                log.warn("Gmail API returned {} for userId={}; refreshing access token and retrying once (refreshAttempted=true)", e.getStatusCode(), user.getId());
                GoogleTokenService.RefreshResult refreshed = googleTokenService.refreshAccessToken(user.getGoogleRefreshToken());
                persistRefreshTokenIfChanged(user, refreshed.refreshToken());
                retriedAfterRefresh = true;
                try {
                    fetchResult = gmailService.fetchRecentMessages(refreshed.accessToken());
                } catch (GmailService.GmailApiException retryError) {
                    log.warn("Gmail API retry after token refresh failed: userId={} status={} refreshAttempted=true", user.getId(), retryError.getStatusCode());
                    throw new IllegalArgumentException(retryError.getMessage(), retryError);
                }
            } else {
                log.warn("Gmail API request failed: userId={} status={} refreshAttempted=false", user.getId(), e.getStatusCode());
                throw new IllegalArgumentException(e.getMessage(), e);
            }
        }

        if (token.refreshed()) {
            log.info("Gmail sync used refreshed access token before fetch: userId={}", user.getId());
        }
        if (retriedAfterRefresh) {
            log.info("Gmail sync recovered after 401/403 by refreshing token: userId={}", user.getId());
        }

        List<GmailService.EmailMessage> messages = fetchResult.messages();
        int rawMatches = 0;
        int entriesSaved = 0;
        int skippedDuplicates = 0;
        String warning = null;
        String error = null;

        for (TrackerTable tracker : trackers) {
            List<GmailService.EmailMessage> pending = new java.util.ArrayList<>();
            for (GmailService.EmailMessage msg : messages) {
                if (emailEntryRepository.existsByTrackerTableIdAndEmailMessageId(tracker.getId(), msg.messageId())) {
                    skippedDuplicates++;
                    continue;
                }
                pending.add(msg);
            }
            if (pending.isEmpty()) continue;

            Map<String, Map<String, Object>> batchResults = new java.util.LinkedHashMap<>();
            boolean usedBatch = false;
            if ("gemini".equals(configured.name()) && configured instanceof GeminiEmailClassifier gemini) {
                try {
                    batchResults = gemini.classifyBatch(tracker, pending, user.getGeminiApiKey());
                    usedBatch = true;
                } catch (Exception e) {
                    String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    log.warn("Gemini batch classification failed for user {} tracker {}: {}", user.getId(), tracker.getId(), reason);
                    warning = "Gemini classification failed for some emails; used rule-based fallback. " + reason;
                }
            }

            for (GmailService.EmailMessage msg : pending) {
                Map<String, Object> data = null;
                try {
                    if (usedBatch) {
                        data = batchResults.get(msg.messageId());
                    } else if ("gemini".equals(configured.name())) {
                        try {
                            data = classifierFactory.getRuleBased().classifyAndExtract(tracker, msg, null);
                            classifierUsed = "RULE_BASED";
                        } catch (Exception fallbackError) {
                            error = "Classifier failed: " + (fallbackError.getMessage() == null ? fallbackError.getClass().getSimpleName() : fallbackError.getMessage());
                            continue;
                        }
                    } else {
                        data = configured.classifyAndExtract(tracker, msg, user.getGeminiApiKey());
                    }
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
        log.info("Sync summary userId={} fetched={} listed={} resultSizeEstimate={} messageFetchFailures={} classifiedMatches={} saved={} skippedDuplicates={} classifier={} refreshedBeforeFetch={} retriedAfter401or403={}",
                user.getId(), messages.size(), fetchResult.listedCount(), fetchResult.resultSizeEstimate(), fetchResult.messageFetchFailures(),
                rawMatches, entriesSaved, skippedDuplicates, classifierUsed, token.refreshed(), retriedAfterRefresh);
        StringBuilder message = new StringBuilder();
        message.append("Fetched ").append(messages.size()).append(" emails ? Saved ").append(entriesSaved)
                .append(" entries using ").append(classifierUsed);
        if (skippedDuplicates > 0) message.append(" (").append(skippedDuplicates).append(" duplicates skipped)");
        message.append(".");
        if (messages.isEmpty()) {
            message.append(" (Gmail returned 0 messages for query 'newer_than:7d -in:spam -in:trash'.)");
        }
        if (fetchResult.messageFetchFailures() > 0) {
            message.append(" ").append(fetchResult.messageFetchFailures()).append(" message(s) could not be loaded.");
        }
        return new SyncResultDto(messages.size(), classifierUsed, rawMatches, entriesSaved, skippedDuplicates, warning, error, message.toString());
    }

    private TokenResolution resolveAccessToken(User user) {
        try {
            OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient("google", user.getGoogleSub());
            if (client != null && client.getAccessToken() != null) {
                OAuth2AccessToken token = client.getAccessToken();
                if (token.getExpiresAt() == null || token.getExpiresAt().isAfter(java.time.Instant.now().plusSeconds(60))) {
                    return new TokenResolution(token.getTokenValue(), false);
                }
            }
        } catch (Exception e) {
            log.debug("Authorized client lookup failed for userId={}: {}", user.getId(), e.getMessage());
        }

        if (canRefresh(user)) {
            GoogleTokenService.RefreshResult refreshed = googleTokenService.refreshAccessToken(user.getGoogleRefreshToken());
            persistRefreshTokenIfChanged(user, refreshed.refreshToken());
            return new TokenResolution(refreshed.accessToken(), true);
        }
        return null;
    }

    private boolean canRefresh(User user) {
        return user.getGoogleRefreshToken() != null && !user.getGoogleRefreshToken().isBlank();
    }

    private void persistRefreshTokenIfChanged(User user, String newRefreshToken) {
        if (newRefreshToken != null && !newRefreshToken.isBlank() && !newRefreshToken.equals(user.getGoogleRefreshToken())) {
            user.setGoogleRefreshToken(newRefreshToken);
            userRepository.save(user);
            log.info("Stored rotated Google refresh token for userId={}", user.getId());
        }
    }

    private record TokenResolution(String accessToken, boolean refreshed) {}
}
