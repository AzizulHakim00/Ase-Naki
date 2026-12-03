package com.azizul.asenaki.report;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportFlagRepository extends JpaRepository<ReportFlag, Long> {
  java.util.List<ReportFlag> findByUserIdInAndReportIdIn(
      java.util.Collection<Long> userIds, java.util.Collection<Long> reportIds,
      org.springframework.data.domain.Pageable pageable);

  long countByUserIdInAndReportIdIn(java.util.Collection<Long> userIds, java.util.Collection<Long> reportIds);

  boolean existsByReportIdAndUserId(Long reportId, Long userId);
}
