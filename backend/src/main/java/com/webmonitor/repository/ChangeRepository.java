package com.webmonitor.repository;

import com.webmonitor.dto.ApiModels.ChangeSummary;
import com.webmonitor.entity.ChangeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ChangeRepository extends JpaRepository<ChangeEvent, Long> {
    Optional<ChangeEvent> findByIdAndWebsiteOwnerEmail(Long id, String email);

    @Query("""
            select count(c) > 0 from ChangeEvent c
            where c.website.owner.email = :email
              and (c.previousScreenshotPath = :filename or c.newScreenshotPath = :filename)
            """)
    boolean hasScreenshot(String email, String filename);

    long countByWebsiteId(Long websiteId);
    List<ChangeSummary> findByWebsiteIdOrderByDetectedAtDescIdDesc(Long websiteId);
}
