package com.dailychecker.dto;

import jakarta.validation.constraints.NotBlank;

public class GeminiKeyRequest {
    @NotBlank
    private String apiKey;

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
}
