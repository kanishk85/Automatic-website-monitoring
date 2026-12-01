package com.webmonitor.repository;

import com.webmonitor.entity.MonitoredWebsite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface WebsiteRepository extends JpaRepository<MonitoredWebsite, Long> {
    List<MonitoredWebsite> findAllByOrderByCreatedAtDescIdDesc();

    @Query("select w.id from MonitoredWebsite w where w.active = true order by coalesce(w.lastAttemptAt, w.lastCheckedAt), w.id")
    List<Long> findActiveIds();
}
