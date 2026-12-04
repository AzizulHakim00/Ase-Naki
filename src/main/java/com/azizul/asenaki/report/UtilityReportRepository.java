package com.azizul.asenaki.report;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilityReportRepository
    extends JpaRepository<UtilityReport, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<UtilityReport> {

  List<UtilityReport> findAllByOrderByReportedAtDesc();

  boolean existsByDemoSeedKey(String demoSeedKey);

  boolean existsByDescription(String description);
}
