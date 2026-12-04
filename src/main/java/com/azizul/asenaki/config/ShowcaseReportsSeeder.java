package com.azizul.asenaki.config;

import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.UserRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(200)
@RequiredArgsConstructor
public class ShowcaseReportsSeeder implements CommandLineRunner {
  private final UtilityReportRepository reports;
  private final AreaRepository areas;
  private final UserRepository users;

  @Override
  @Transactional
  public void run(String... args) {
    var owner = users.findByEmailIgnoreCase(DemoAccountsSeeder.USER_EMAIL).orElseThrow();
    var demoIds = java.util.stream.Stream.of(DemoAccountsSeeder.USER_EMAIL, DemoAccountsSeeder.ADMIN_EMAIL)
        .map(users::findByEmailIgnoreCase).flatMap(java.util.Optional::stream)
        .map(com.azizul.asenaki.user.UserAccount::getId).toList();
    for (var existing : reports.findAll((r,q,cb) -> cb.and(r.get("reporter").get("id").in(demoIds), cb.isFalse(r.get("demonstration"))))) {
      existing.setDemonstration(true);
      reports.save(existing);
    }
    var available = areas.findAllByOrderByNameAsc();
    String[][] scenarios = {
      {"Mirpur 10", "ELECTRICITY", "UNAVAILABLE", "Power interruption", "A sample neighbourhood power interruption, with a clear area and observation for neighbours to review."},
      {"Dhanmondi 27", "GAS", "LOW_PRESSURE", "Low gas pressure", "A sample report describing reduced gas pressure during the morning cooking period."},
      {"Banani", "BROADBAND", "UNSTABLE", "Intermittent broadband", "A sample broadband report describing intermittent connectivity and repeated router reconnections."},
      {"Badda", "WATER", "LOW_PRESSURE", "Reduced water flow", "A sample observation about lower water pressure in nearby residential buildings."},
      {"Gulshan 2", "MOBILE_NETWORK", "UNSTABLE", "Mobile data disruption", "A sample mobile network observation about slower data and intermittent connectivity."},
      {"Uttara Sector 7", "ELECTRICITY", "AVAILABLE", "Power restored", "A sample follow-up showing how a neighbour can report restored electricity after an interruption."},
      {"Bashundhara R/A", "BROADBAND", "MAINTENANCE", "Connection maintenance", "A sample report about planned broadband maintenance. No real provider notice is implied."},
      {"Mohammadpur", "WATER", "AVAILABLE", "Water supply restored", "A sample follow-up describing normal water flow after a temporary interruption."},
      {"Jatrabari", "GAS", "AVAILABLE", "Normal gas pressure", "A sample positive update demonstrating how residents can share a return to normal gas pressure."},
      {"GEC Circle", "BROADBAND", "UNAVAILABLE", "Broadband interruption", "A sample connectivity report from Chattogram, showing coverage beyond Dhaka."},
      {"Shaheb Bazar", "WATER", "AVAILABLE", "Local water update", "A sample residential water observation from Rajshahi for exploring the area-based reporting workflow."},
      {"Khilgaon", "GAS", "UNSTABLE", "Changing gas pressure", "A sample report describing fluctuating gas pressure with enough context for a follow-up."},
      {"Motijheel", "ELECTRICITY", "MAINTENANCE", "Power maintenance scenario", "A sample power maintenance scenario. This does not represent an official outage or maintenance notice."},
      {"Farmgate", "MOBILE_NETWORK", "AVAILABLE", "Mobile data restored", "A sample follow-up showing how a member can update neighbours when mobile connectivity improves."},
      {"Aftabnagar", "WATER", "UNAVAILABLE", "Water interruption", "A sample neighbourhood report illustrating how to describe a local water interruption."},
      {"Wari", "ELECTRICITY", "UNSTABLE", "Intermittent power", "A sample observation about intermittent electricity, without claiming a restoration time."},
      {"Adabor", "BROADBAND", "AVAILABLE", "Broadband restored", "A sample restoration report with clear wording and an area for neighbours to search."},
      {"Anderkilla", "MOBILE_NETWORK", "UNSTABLE", "Network quality update", "A sample mobile connectivity observation from Chattogram for testing search and moderation."}
    };
    for (int i = 0; i < scenarios.length; i++) {
      String key = "showcase-v1-" + i;
      if (reports.existsByDemoSeedKey(key)) continue;
      var item = scenarios[i];
      var area = available.stream().filter(a -> a.getName().equals(item[0])).findFirst();
      if (area.isEmpty()) continue;
      var report = new UtilityReport();
      report.setDemoSeedKey(key);
      report.setDemonstration(true);
      report.setReporter(owner);
      report.setArea(area.get());
      report.setUtilityType(UtilityType.valueOf(item[1]));
      report.setStatus(UtilityStatus.valueOf(item[2]));
      report.setProvider("Demonstration scenario");
      report.setDescription(item[3] + ". " + item[4]);
      report.setReportedAt(LocalDateTime.now().minusHours(48 + i));
      report.setUpdatedAt(report.getReportedAt());
      reports.save(report);
    }
  }
}
