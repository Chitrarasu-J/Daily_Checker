package com.dailychecker.dto;

public record UserDto(
        Long id,
        String name,
        String email,
        String pictureUrl,
        boolean gmailConnected,
        boolean geminiConnected,
        String syncTime,
        String clearTime,
        String timezone
) {}
