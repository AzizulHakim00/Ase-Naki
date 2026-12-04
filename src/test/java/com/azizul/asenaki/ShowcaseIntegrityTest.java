package com.azizul.asenaki;

import static org.assertj.core.api.Assertions.*;

import com.azizul.asenaki.config.ShowcaseReportsSeeder;
import com.azizul.asenaki.report.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ShowcaseIntegrityTest {
  @Autowired HomeShowcaseService showcase;
  @Autowired ReportService reports;
  @Autowired UtilityReportRepository repository;
  @Autowired ShowcaseReportsSeeder seeder;

  @Test void databaseScenariosStayOutOfRealReportsAndServiceSummaries() {
    var samples = showcase.demoReports();
    assertThat(samples).hasSize(18).allMatch(UtilityReport::isDemonstration);
    assertThat(samples.stream().map(UtilityReport::getUtilityType).distinct()).hasSize(5);
    assertThat(reports.search(null, null, null, "", 0).getContent())
        .noneMatch(UtilityReport::isDemonstration);
    assertThat(showcase.utilitySummaries()).hasSize(4).allSatisfy(summary -> {
      if (summary.latest() != null) assertThat(summary.latest().isDemonstration()).isFalse();
      long expected = repository.count((r,q,cb) -> cb.and(cb.isFalse(r.get("hidden")),
          cb.isFalse(r.get("demonstration")), cb.equal(r.get("utilityType"),summary.utility())));
      assertThat(summary.count()).isEqualTo(expected);
    });
  }

  @Test void restartDoesNotDuplicateSamplesOrUndoModeration() {
    var sample = showcase.demoReports().getFirst();
    long before = repository.count();
    sample.setHidden(true);
    repository.saveAndFlush(sample);
    seeder.run();
    assertThat(repository.count()).isEqualTo(before);
    assertThat(repository.findById(sample.getId()).orElseThrow().isHidden()).isTrue();
    assertThat(showcase.demoReports()).noneMatch(r -> r.getId().equals(sample.getId()));
  }

  @Test void demoUserReportsAreAutomaticallyMarkedAsScenarios() {
    var sample = showcase.demoReports().getFirst();
    var form = new ReportForm();
    form.setAreaId(sample.getArea().getId());
    form.setUtilityType(UtilityType.ELECTRICITY);
    form.setStatus(UtilityStatus.AVAILABLE);
    form.setDescription("Demonstration workflow test report with clear context.");
    var created = reports.saveReport(form, "showcase.user@asenaki.bd");
    assertThat(created.isDemonstration()).isTrue();
    assertThat(reports.search(null,null,null,"Demonstration workflow test",0).getContent()).isEmpty();
    form.setVersion(created.getVersion());
    reports.update(created.getId(), form, "showcase.admin@asenaki.bd", true);
    assertThat(repository.findById(created.getId()).orElseThrow().isDemonstration()).isTrue();
  }
}
