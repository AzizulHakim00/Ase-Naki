package com.azizul.asenaki.report;

import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HomeShowcaseService {
  private final UtilityReportRepository reports;

  public record UtilitySummary(UtilityType utility, long count, UtilityReport latest) {}

  @Transactional(readOnly = true)
  public List<UtilitySummary> utilitySummaries() {
    return List.of(UtilityType.GAS, UtilityType.WATER, UtilityType.BROADBAND, UtilityType.MOBILE_NETWORK)
        .stream().map(utility -> {
          org.springframework.data.jpa.domain.Specification<UtilityReport> scope = (r,q,cb) -> cb.and(
              cb.isFalse(r.get("hidden")), cb.isFalse(r.get("demonstration")),
              cb.equal(r.get("utilityType"), utility));
          var latest = reports.findAll(scope, PageRequest.of(0,1,Sort.by("reportedAt").descending()))
              .getContent().stream().findFirst().orElse(null);
          return new UtilitySummary(utility, reports.count(scope), latest);
        }).toList();
  }

  @Transactional(readOnly = true)
  public List<UtilityReport> demoReports() {
    return reports.findAll((r,q,cb) -> cb.and(cb.isTrue(r.get("demonstration")), cb.isFalse(r.get("hidden"))),
        PageRequest.of(0,18,Sort.by("reportedAt").descending())).getContent();
  }
}
