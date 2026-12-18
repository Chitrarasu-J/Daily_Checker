package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GeminiClientService {
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String MODELS_ENDPOINT = BASE_URL + "/models";
    private static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String generateEndpoint;

    public GeminiClientService(RestClient restClient, ObjectMapper objectMapper,
                               @Value("${GEMINI_MODEL:gemini-3.5-flash-lite}") String model) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        String resolvedModel = (model == null || model.isBlank()) ? DEFAULT_MODEL : model.trim();
        this.generateEndpoint = BASE_URL + "/models/" + resolvedModel + ":generateContent";
    }

    public void verifyApiKey(String apiKey) {
        String key = sanitizeApiKey(apiKey);
        try {
            java.net.URI uri = org.springframework.web.util.UriComponentsBuilder.fromHttpUrl(MODELS_ENDPOINT).build(true).toUri();
            restClient.get()
                    .uri(uri)
                    .header("x-goog-api-key", key)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw new IllegalArgumentException("Gemini key verification failed: " + describeError(e));
        } catch (Exception e) {
            throw new IllegalArgumentException("Gemini key verification failed: " + safeMessage(e));
        }
    }

    public String classifyAndExtract(String apiKey, String systemPrompt, String userPrompt) {
        return generateText(apiKey, systemPrompt + "\n\n" + userPrompt, true);
    }

    private String generateText(String apiKey, String prompt, boolean jsonMode) {
        String key = sanitizeApiKey(apiKey);
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
            if (jsonMode) {
                body.put("generationConfig", Map.of("responseMimeType", "application/json"));
            }
            java.net.URI uri = org.springframework.web.util.UriComponentsBuilder.fromHttpUrl(generateEndpoint).build(true).toUri();
            String response = restClient.post()
                    .uri(uri)
                    .header("x-goog-api-key", key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new IllegalArgumentException("Gemini returned no candidates");
            }
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : candidates.get(0).path("content").path("parts")) {
                if (part.has("text")) sb.append(part.get("text").asText());
            }
            return sb.toString().trim();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw new IllegalArgumentException("Gemini API error: " + describeError(e));
        } catch (Exception e) {
            throw new IllegalArgumentException("Gemini API error: " + safeMessage(e));
        }
    }

    private String sanitizeApiKey(String apiKey) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Gemini API key is required");
        }
        return apiKey.trim();
    }

    private String describeError(RestClientResponseException e) {
        String detail = extractApiMessage(e.getResponseBodyAsString());
        String status = "HTTP " + e.getStatusCode().value();
        if (detail == null || detail.isBlank()) {
            return status;
        }
        return status + " " + detail;
    }

    private String extractApiMessage(String body) {
        if (body == null || body.isBlank()) return null;
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode message = root.path("error").path("message");
            if (message.isTextual() && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (Exception ignored) {
        }
        String compact = body.replaceAll("\\s+", " ").trim();
        return compact.length() > 300 ? compact.substring(0, 300) + "..." : compact;
    }

    private String safeMessage(Exception e) {
        String msg = e.getMessage();
        return (msg == null || msg.isBlank()) ? e.getClass().getSimpleName() : msg;
    }
}
