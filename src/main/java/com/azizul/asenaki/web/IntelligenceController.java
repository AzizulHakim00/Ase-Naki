package com.azizul.asenaki.web;

import com.azizul.asenaki.intelligence.*;
import com.azizul.asenaki.location.*;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class IntelligenceController {
  private final InvestigationService agent;
  private final InvestigationRepository history;
  private final EvidenceRepository evidence;
  private final NoticeCollector collector;
  private final AreaRepository areas;
  private final UserService users;
  private final UtilityReportRepository reports;

  @GetMapping("/assistant")
  public String assistant(Authentication auth, Model model) {
    model.addAttribute("areas", areas.findAllByOrderByNameAsc());
    model.addAttribute(
        "history",
        history.findTop10ByUserIdOrderByCreatedAtDesc(users.findByEmail(auth.getName()).getId()));
    model.addAttribute("evidence", evidence.findTop30ByOrderByFetchedAtDesc());
    return "assistant";
  }

  @PostMapping("/assistant")
  public String ask(
      @RequestParam String question,
      @RequestParam(required = false) Long areaId,
      Authentication auth,
      Model model) {
    try {
      agent.investigate(question, areaId, auth.getName());
    } catch (IllegalArgumentException ex) {
      model.addAttribute("message", ex.getMessage());
    }
    return assistant(auth, model);
  }

  @GetMapping("/incidents")
  @Transactional(readOnly = true)
  public String incidents(Model model) {
    var recent =
        reports
            .findAll(
                (r, q, cb) ->
                    cb.and(
                        cb.isFalse(r.get("hidden")),
                        cb.isFalse(r.get("demonstration")),
                        cb.or(
                            cb.greaterThan(r.get("reportedAt"), LocalDateTime.now().minusHours(24)),
                            cb.greaterThan(
                                r.get("updatedAt"), LocalDateTime.now().minusHours(24)))),
                org.springframework.data.domain.PageRequest.of(
                    0, 500, org.springframework.data.domain.Sort.by("reportedAt").descending()))
            .getContent();
    var groups = new LinkedHashMap<String, List<UtilityReport>>();
    for (var report : recent) {
      String key =
          report.getArea().getDisplayName()
              + " · "
              + report.getUtilityType().getLabel()
              + " · "
              + (report.getProvider() == null
                  ? "Unspecified provider"
                  : report.getProvider().toLowerCase(Locale.ROOT));
      groups.computeIfAbsent(key, k -> new ArrayList<>()).add(report);
    }
    var cards = new ArrayList<Map<String, Object>>();
    for (var entry : groups.entrySet()) {
      var list = entry.getValue();
      var fresh =
          list.stream()
              .filter(
                  x ->
                      (x.getUpdatedAt() == null ? x.getReportedAt() : x.getUpdatedAt())
                          .isAfter(LocalDateTime.now().minusMinutes(60)))
              .toList();
      boolean working = fresh.stream().anyMatch(x -> x.getStatus() == UtilityStatus.AVAILABLE),
          affected = fresh.stream().anyMatch(x -> x.getStatus() != UtilityStatus.AVAILABLE);
      long independent = fresh.stream().map(x -> x.getReporter().getId()).distinct().count();
      String state =
          fresh.isEmpty()
              ? "Stale observations"
              : working && affected
                  ? "Conflicting observations"
                  : affected
                      ? (independent >= 3
                          ? "Corroborated community disruption"
                          : "Reported disruption")
                      : "Working reported; local availability unverified";
      cards.add(
          Map.of(
              "name",
              entry.getKey(),
              "state",
              state,
              "count",
              independent,
              "reports",
              list.subList(0, Math.min(5, list.size()))));
    }
    model.addAttribute("incidents", cards);
    model.addAttribute("evidence", evidence.findTop30ByOrderByFetchedAtDesc());
    return "incidents";
  }

  @PostMapping("/admin/notices/collect")
  public String collect() {
    collector.collect();
    return "redirect:/admin/sources";
  }

  @GetMapping("/admin/sources")
  public String sources(Model model) {
    model.addAttribute("health", collector.health());
    model.addAttribute("evidence", evidence.findTop30ByOrderByFetchedAtDesc());
    return "sources";
  }

  @PostMapping("/admin/notices/{id}/review")
  public String review(@PathVariable Long id) {
    var item = evidence.findById(id).orElseThrow();
    item.setReviewed(true);
    evidence.save(item);
    return "redirect:/admin/sources";
  }
}
