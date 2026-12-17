package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import com.dailychecker.entity.User;
import com.dailychecker.repository.EmailEntryRepository;
import com.dailychecker.repository.TrackerTableRepository;
import com.dailychecker.repository.UserRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailySchedulerService {
    private static final Logger log = LoggerFactory.getLogger(DailySchedulerService.class);

    private final UserRepository userRepository;
    private final TrackerTableRepository trackerTableRepository;
    private final EmailEntryRepository emailEntryRepository;
    private final SyncService syncService;

    public DailySchedulerService(UserRepository userRepository, TrackerTableRepository trackerTableRepository,
                                 EmailEntryRepository emailEntryRepository, SyncService syncService) {
        this.userRepository = userRepository;
        this.trackerTableRepository = trackerTableRepository;
        this.emailEntryRepository = emailEntryRepository;
        this.syncService = syncService;
    }

    @Scheduled(cron = "0 * * * * *")
    public void tick() {
        List<User> users = userRepository.findAll();
        for (User user : users) {
            try {
                processUser(user);
            } catch (Exception e) {
                log.warn("Scheduler error for user {}: {}", user.getId(), e.getMessage());
            }
        }
    }

    protected void processUser(User user) {
        ZoneId zoneId;
        try { zoneId = ZoneId.of(user.getTimezone()); } catch (Exception e) { zoneId = ZoneId.of("Asia/Kolkata"); }
        ZonedDateTime now = ZonedDateTime.now(zoneId);
        String today = LocalDate.now(zoneId).toString();
        String currentHm = String.format("%02d:%02d", now.getHour(), now.getMinute());

        if (currentHm.equals(user.getClearTime()) && !today.equals(user.getLastClearDate())) {
            emailEntryRepository.deleteAllByUserId(user.getId());
            user.setLastClearDate(today);
            userRepository.save(user);
            log.info("Cleared entries for user {} on {}", user.getId(), today);
        }

        if (currentHm.equals(user.getSyncTime()) && !today.equals(user.getLastSyncDate())) {
            boolean hasTrackers = !trackerTableRepository.findAllByUserIdOrderByCreatedAtAsc(user.getId()).isEmpty();
            boolean hasGmail = user.getGoogleRefreshToken() != null && !user.getGoogleRefreshToken().isBlank();
            if (hasTrackers && hasGmail) {
                log.info("Running scheduled sync for user {} at {} {}", user.getId(), today, currentHm);
                syncService.syncNow(user);
            } else {
                user.setLastSyncDate(today);
                userRepository.save(user);
            }
        }
    }
}
