package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class GoogleTokenService {
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String clientSecret;

    public GoogleTokenService(RestClient restClient, ObjectMapper objectMapper,
                              @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
                              @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String refreshAccessToken(String refreshToken) {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            form.add("refresh_token", refreshToken);
            form.add("grant_type", "refresh_token");

            String body = restClient.post()
                    .uri("https://oauth2.googleapis.com/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(String.class);
            JsonNode json = objectMapper.readTree(body == null ? "{}" : body);
            if (json.hasNonNull("access_token")) {
                return json.get("access_token").asText();
            }
            throw new IllegalArgumentException("No access_token in Google refresh response");
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to refresh Google access token: " + e.getMessage(), e);
        }
    }
}
