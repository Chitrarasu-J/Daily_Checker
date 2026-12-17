package com.dailychecker.controller;

import com.dailychecker.dto.SyncResultDto;
import com.dailychecker.entity.User;
import com.dailychecker.service.SyncService;
import com.dailychecker.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sync")
public class SyncController {
    private final SyncService syncService;
    private final UserService userService;

    public SyncController(SyncService syncService, UserService userService) {
        this.syncService = syncService;
        this.userService = userService;
    }

    @PostMapping("/now")
    public ResponseEntity<SyncResultDto> syncNow(Authentication authentication) {
        User user = userService.getCurrentUser(authentication);
        return ResponseEntity.ok(syncService.syncNow(user));
    }
}
