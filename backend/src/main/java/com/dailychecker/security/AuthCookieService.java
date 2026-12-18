package com.dailychecker.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AuthCookieService {
    public static final String COOKIE_NAME = "dc_auth";
    public static final int MAX_AGE_SECONDS = 30 * 24 * 60 * 60;

    private final ObjectMapper objectMapper;
    private final byte[] secret;

    public AuthCookieService(ObjectMapper objectMapper,
                             @Value("${app.aes-secret-key:${AES_SECRET_KEY:}}") String configuredSecret) {
        this.objectMapper = objectMapper;
        String s = configuredSecret;
        if (s == null || s.isBlank()) {
            s = System.getenv("AES_SECRET_KEY");
        }
        if (s == null || s.isBlank()) {
            throw new IllegalStateException("AES_SECRET_KEY is required for auth cookie signing");
        }
        this.secret = s.getBytes(StandardCharsets.UTF_8);
    }

    public String createToken(String googleSub) {
        try {
            long exp = Instant.now().getEpochSecond() + MAX_AGE_SECONDS;
            String payloadJson = objectMapper.writeValueAsString(Map.of("sub", googleSub, "exp", exp));
            String payload = base64Url(payloadJson.getBytes(StandardCharsets.UTF_8));
            String sig = sign(payload);
            return payload + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create auth token", e);
        }
    }

    public String verifyAndGetSub(String token) {
        try {
            if (token == null || token.isBlank()) return null;
            int dot = token.lastIndexOf('.');
            if (dot <= 0) return null;
            String payload = token.substring(0, dot);
            String sig = token.substring(dot + 1);
            if (!constantTimeEquals(sig, sign(payload))) return null;
            byte[] payloadBytes = Base64.getUrlDecoder().decode(payload);
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(payloadBytes, Map.class);
            Object sub = map.get("sub");
            Object exp = map.get("exp");
            if (!(sub instanceof String) || ((String) sub).isBlank()) return null;
            long expVal = exp instanceof Number ? ((Number) exp).longValue() : Long.parseLong(String.valueOf(exp));
            if (Instant.now().getEpochSecond() > expVal) return null;
            return (String) sub;
        } catch (Exception e) {
            return null;
        }
    }

    private String sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return base64Url(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        if (x.length != y.length) return false;
        int r = 0;
        for (int i = 0; i < x.length; i++) r |= x[i] ^ y[i];
        return r == 0;
    }
}
