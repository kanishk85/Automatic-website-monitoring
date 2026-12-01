package com.webmonitor.repository;

import com.webmonitor.dto.ApiModels.ChangeSummary;
import com.webmonitor.entity.ChangeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChangeRepository extends JpaRepository<ChangeEvent, Long> {
    long countByWebsiteId(Long websiteId);
    List<ChangeSummary> findByWebsiteIdOrderByDetectedAtDescIdDesc(Long websiteId);
}
