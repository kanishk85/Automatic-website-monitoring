package com.webmonitor.repository;

import com.webmonitor.entity.MonitoredWebsite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface WebsiteRepository extends JpaRepository<MonitoredWebsite, Long> {
    List<MonitoredWebsite> findByOwnerEmailOrderByCreatedAtDescIdDesc(String email);
    Optional<MonitoredWebsite> findByIdAndOwnerEmail(Long id, String email);
    long countByOwnerId(Long ownerId);
    boolean existsByOwnerEmailAndPreviousScreenshotPath(String email, String filename);

    @Query("select w.id from MonitoredWebsite w where w.active = true and w.owner is not null order by coalesce(w.lastAttemptAt, w.lastCheckedAt), w.id")
    List<Long> findActiveIds();
}
