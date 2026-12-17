package com.dailychecker.dto;

public record SyncResultDto(int fetchedMessages, int createdEntries, String classifierUsed, String message) {}
