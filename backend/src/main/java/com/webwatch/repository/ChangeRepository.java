package com.webwatch.repository;

import com.webwatch.dto.ApiModels.ChangeSummary;
import com.webwatch.entity.ChangeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChangeRepository extends JpaRepository<ChangeEvent, Long> {
    long countByWebsiteId(Long websiteId);
    List<ChangeSummary> findByWebsiteIdOrderByDetectedAtDescIdDesc(Long websiteId);
}
