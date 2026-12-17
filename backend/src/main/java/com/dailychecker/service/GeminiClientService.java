package com.dailychecker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GeminiClientService {
    private static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GeminiClientService(RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public void verifyApiKey(String apiKey) {
        String prompt = "Reply with JSON {\"ok\":true}.";
        String text = generateText(apiKey, prompt, true);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Gemini key verification failed: empty response");
        }
    }

    public String classifyAndExtract(String apiKey, String systemPrompt, String userPrompt) {
        return generateText(apiKey, systemPrompt + "\n\n" + userPrompt, true);
    }

    private String generateText(String apiKey, String prompt, boolean jsonMode) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
            if (jsonMode) {
                body.put("generationConfig", Map.of("responseMimeType", "application/json"));
            }
            String response = restClient.post()
                    .uri(ENDPOINT + "?key={key}", apiKey.trim())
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
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Gemini request failed";
            throw new IllegalArgumentException("Gemini API error: " + msg);
        }
    }
}
