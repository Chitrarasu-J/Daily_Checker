package com.dailychecker.controller;

import com.dailychecker.dto.EmailEntryDto;
import com.dailychecker.entity.TrackerTable;
import com.dailychecker.entity.User;
import com.dailychecker.repository.EmailEntryRepository;
import com.dailychecker.service.TrackerService;
import com.dailychecker.service.UserService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trackers/{trackerId}/entries")
public class EntryController {
    private final EmailEntryRepository emailEntryRepository;
    private final TrackerService trackerService;
    private final UserService userService;
    private final ObjectMapper objectMapper;

    public EntryController(EmailEntryRepository emailEntryRepository, TrackerService trackerService, UserService userService, ObjectMapper objectMapper) {
        this.emailEntryRepository = emailEntryRepository;
        this.trackerService = trackerService;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public ResponseEntity<List<EmailEntryDto>> list(Authentication authentication, @PathVariable Long trackerId) {
        User user = userService.getCurrentUser(authentication);
        TrackerTable table = trackerService.getOwnedEntity(user, trackerId);
        List<EmailEntryDto> entries = emailEntryRepository
                .findAllByTrackerTableIdAndUserIdOrderByReceivedAtDescCreatedAtDesc(table.getId(), user.getId())
                .stream()
                .map(e -> new EmailEntryDto(
                        e.getId(),
                        readMap(e.getExtractedDataJson()),
                        e.getMailLink(),
                        e.getEmailMessageId(),
                        e.getThreadId(),
                        e.getFromAddress(),
                        e.getSubject(),
                        e.getSnippet(),
                        e.getReceivedAt()
                ))
                .toList();
        return ResponseEntity.ok(entries);
    }

    private Map<String, Object> readMap(String json) {
        try {
            if (json == null || json.isBlank()) return Map.of();
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
