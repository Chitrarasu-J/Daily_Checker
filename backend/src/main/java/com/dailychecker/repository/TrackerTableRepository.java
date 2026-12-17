package com.dailychecker.repository;

import com.dailychecker.entity.TrackerTable;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackerTableRepository extends JpaRepository<TrackerTable, Long> {
    List<TrackerTable> findAllByUserIdOrderByCreatedAtAsc(Long userId);
    Optional<TrackerTable> findByIdAndUserId(Long id, Long userId);
}
