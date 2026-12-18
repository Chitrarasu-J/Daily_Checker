package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GoogleTokenService {
    private static final Logger log = LoggerFactory.getLogger(GoogleTokenService.class);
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

    public RefreshResult refreshAccessToken(String refreshToken) {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            form.add("refresh_token", refreshToken);
            form.add("grant_type", "refresh_token");

            java.net.URI tokenUri = org.springframework.web.util.UriComponentsBuilder
                    .fromHttpUrl("https://oauth2.googleapis.com/token")
                    .build(true)
                    .toUri();
            String body = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(String.class);
            JsonNode json = objectMapper.readTree(body == null ? "{}" : body);
            if (json.hasNonNull("access_token")) {
                String accessToken = json.get("access_token").asText();
                String newRefreshToken = json.hasNonNull("refresh_token") ? json.get("refresh_token").asText() : null;
                log.info("Google token refresh succeeded (refresh_token_rotated={})", newRefreshToken != null && !newRefreshToken.isBlank());
                return new RefreshResult(accessToken, newRefreshToken);
            }
            String err = json.hasNonNull("error") ? json.get("error").asText() : "unknown_error";
            String desc = json.hasNonNull("error_description") ? json.get("error_description").asText() : "No access_token in Google refresh response";
            throw new IllegalArgumentException("Google token refresh failed: " + err + " - " + desc);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RestClientResponseException e) {
            String details = safeBody(e.getResponseBodyAsString());
            log.warn("Google token refresh HTTP error status={} body={}", e.getStatusCode().value(), details);
            throw new IllegalArgumentException("Google token refresh failed (HTTP " + e.getStatusCode().value() + "): " + details, e);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to refresh Google access token: " + e.getMessage(), e);
        }
    }

    private String safeBody(String body) {
        if (body == null || body.isBlank()) return "empty response";
        String trimmed = body.replaceAll("\\s+", " ").trim();
        return trimmed.length() > 300 ? trimmed.substring(0, 300) + "..." : trimmed;
    }

    public record RefreshResult(String accessToken, String refreshToken) {}
}
