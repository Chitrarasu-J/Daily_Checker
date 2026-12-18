package com.dailychecker.service;

import com.dailychecker.dto.TrackerRequest;
import com.dailychecker.dto.TrackerDto;
import com.dailychecker.entity.TrackerTable;
import com.dailychecker.entity.User;
import com.dailychecker.repository.EmailEntryRepository;
import com.dailychecker.repository.TrackerTableRepository;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackerService {
    private static final Logger log = LoggerFactory.getLogger(TrackerService.class);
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
        TrackerTable saved = trackerTableRepository.save(table);
        log.info("Tracker created userId={} trackerId={} name={}", user.getId(), saved.getId(), saved.getName());
        return TrackerDto.from(saved);
    }

    @Transactional
    public TrackerDto update(User user, Long id, TrackerRequest req) {
        TrackerTable table = trackerTableRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Tracker not found"));
        apply(table, req);
        TrackerTable saved = trackerTableRepository.saveAndFlush(table);
        log.info("Tracker updated userId={} trackerId={} columns={}", user.getId(), saved.getId(), saved.getColumns().size());
        return TrackerDto.from(saved);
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
        List<String> columns = req.getColumns() == null ? List.of() : req.getColumns().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (columns.isEmpty()) {
            throw new IllegalArgumentException("At least one column is required");
        }
        if (table.getColumns() == null) {
            table.setColumns(new ArrayList<>());
        }
        table.getColumns().clear();
        table.getColumns().addAll(columns);
        table.setEmptyMessage(req.getEmptyMessage() != null && !req.getEmptyMessage().isBlank() ? req.getEmptyMessage().trim() : "Nothing matched today.");
        table.setFallbackKeywords(req.getFallbackKeywords() != null ? req.getFallbackKeywords().trim() : "");
    }
}
