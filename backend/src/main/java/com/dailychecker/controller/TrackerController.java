package com.dailychecker.controller;

import com.dailychecker.dto.TrackerDto;
import com.dailychecker.dto.TrackerRequest;
import com.dailychecker.entity.User;
import com.dailychecker.service.TrackerService;
import com.dailychecker.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trackers")
public class TrackerController {

    private final TrackerService trackerService;
    private final UserService userService;

    public TrackerController(TrackerService trackerService, UserService userService) {
        this.trackerService = trackerService;
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<TrackerDto>> list(Authentication authentication) {
        User user = userService.getCurrentUser(authentication);
        return ResponseEntity.ok(trackerService.list(user));
    }

    @PostMapping
    public ResponseEntity<TrackerDto> create(Authentication authentication, @Valid @RequestBody TrackerRequest request) {
        User user = userService.getCurrentUser(authentication);
        return ResponseEntity.ok(trackerService.create(user, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TrackerDto> update(Authentication authentication, @PathVariable Long id, @Valid @RequestBody TrackerRequest request) {
        User user = userService.getCurrentUser(authentication);
        return ResponseEntity.ok(trackerService.update(user, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        User user = userService.getCurrentUser(authentication);
        trackerService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
