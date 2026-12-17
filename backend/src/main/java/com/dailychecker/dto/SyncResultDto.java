package com.dailychecker.dto;

public record SyncResultDto(
        int emailsFetched,
        String classifierUsed,
        int rawMatches,
        int entriesSaved,
        int skippedDuplicates,
        String warning,
        String error,
        String message
) {}
