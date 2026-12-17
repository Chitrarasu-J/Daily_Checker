package com.dailychecker.controller;

import com.dailychecker.dto.GeminiKeyRequest;
import com.dailychecker.dto.ScheduleRequest;
import com.dailychecker.entity.User;
import com.dailychecker.service.SettingsService;
import com.dailychecker.service.UserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsService settingsService;
    private final UserService userService;

    public SettingsController(SettingsService settingsService, UserService userService) {
        this.settingsService = settingsService;
        this.userService = userService;
    }

    @PostMapping("/gemini-key")
    public ResponseEntity<Map<String, Object>> saveGeminiKey(Authentication authentication, @Valid @RequestBody GeminiKeyRequest request) {
        User user = userService.getCurrentUser(authentication);
        settingsService.saveGeminiKey(user, request.getApiKey());
        return ResponseEntity.ok(Map.of("ok", true, "message", "Gemini key verified and saved."));
    }

    @PutMapping("/schedule")
    public ResponseEntity<Map<String, Object>> updateSchedule(Authentication authentication, @Valid @RequestBody ScheduleRequest request) {
        User user = userService.getCurrentUser(authentication);
        settingsService.updateSchedule(user, request);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
