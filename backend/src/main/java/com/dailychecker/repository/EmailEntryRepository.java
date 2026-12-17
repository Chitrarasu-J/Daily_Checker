package com.dailychecker.repository;

import com.dailychecker.entity.EmailEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailEntryRepository extends JpaRepository<EmailEntry, Long> {
    List<EmailEntry> findAllByTrackerTableIdAndUserIdOrderByReceivedAtDescCreatedAtDesc(Long trackerTableId, Long userId);
    boolean existsByTrackerTableIdAndEmailMessageId(Long trackerTableId, String emailMessageId);
    void deleteAllByUserId(Long userId);
    void deleteAllByTrackerTableId(Long trackerTableId);
}
