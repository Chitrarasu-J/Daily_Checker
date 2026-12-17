package com.dailychecker.dto;

import java.time.Instant;
import java.util.Map;

public record EmailEntryDto(
        Long id,
        Map<String, Object> extractedData,
        String mailLink,
        String emailMessageId,
        String threadId,
        String from,
        String subject,
        String snippet,
        Instant receivedAt
) {}
