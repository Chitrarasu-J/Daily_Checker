package com.dailychecker.service;

import com.dailychecker.dto.ScheduleRequest;
import com.dailychecker.entity.User;
import com.dailychecker.repository.UserRepository;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {
    private final UserRepository userRepository;
    private final GeminiClientService geminiClientService;

    public SettingsService(UserRepository userRepository, GeminiClientService geminiClientService) {
        this.userRepository = userRepository;
        this.geminiClientService = geminiClientService;
    }

    @Transactional
    public void saveGeminiKey(User user, String apiKey) {
        geminiClientService.verifyApiKey(apiKey);
        user.setGeminiApiKey(apiKey.trim());
        userRepository.save(user);
    }

    @Transactional
    public void updateSchedule(User user, ScheduleRequest req) {
        ZoneId.of(req.getTimezone());
        user.setSyncTime(req.getSyncTime());
        user.setClearTime(req.getClearTime());
        user.setTimezone(req.getTimezone());
        userRepository.save(user);
    }
}
