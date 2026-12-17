package com.dailychecker.service;

import com.dailychecker.dto.TrackerRequest;
import com.dailychecker.dto.TrackerDto;
import com.dailychecker.entity.TrackerTable;
import com.dailychecker.entity.User;
import com.dailychecker.repository.EmailEntryRepository;
import com.dailychecker.repository.TrackerTableRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackerService {
    private final TrackerTableRepository trackerTableRepository;
    private final EmailEntryRepository emailEntryRepository;

    public TrackerService(TrackerTableRepository trackerTableRepository, EmailEntryRepository emailEntryRepository) {
        this.trackerTableRepository = trackerTableRepository;
        this.emailEntryRepository = emailEntryRepository;
    }

    @Transactional(readOnly = true)
    public List<TrackerDto> list(User user) {
        return trackerTableRepository.findAllByUserIdOrderByCreatedAtAsc(user.getId()).stream().map(TrackerDto::from).toList();
    }

    @Transactional
    public TrackerDto create(User user, TrackerRequest req) {
        TrackerTable table = new TrackerTable();
        table.setUser(user);
        apply(table, req);
        return TrackerDto.from(trackerTableRepository.save(table));
    }

    @Transactional
    public TrackerDto update(User user, Long id, TrackerRequest req) {
        TrackerTable table = trackerTableRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Tracker not found"));
        apply(table, req);
        return TrackerDto.from(trackerTableRepository.save(table));
    }

    @Transactional
    public void delete(User user, Long id) {
        TrackerTable table = trackerTableRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Tracker not found"));
        emailEntryRepository.deleteAllByTrackerTableId(table.getId());
        trackerTableRepository.delete(table);
    }

    @Transactional(readOnly = true)
    public TrackerTable getOwnedEntity(User user, Long id) {
        return trackerTableRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Tracker not found"));
    }

    private void apply(TrackerTable table, TrackerRequest req) {
        table.setName(req.getName().trim());
        table.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        table.setColumns(req.getColumns().stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
        table.setEmptyMessage(req.getEmptyMessage() != null && !req.getEmptyMessage().isBlank() ? req.getEmptyMessage().trim() : "Nothing matched today.");
        table.setFallbackKeywords(req.getFallbackKeywords() != null ? req.getFallbackKeywords().trim() : "");
        if (table.getColumns().isEmpty()) {
            throw new IllegalArgumentException("At least one column is required");
        }
    }
}
