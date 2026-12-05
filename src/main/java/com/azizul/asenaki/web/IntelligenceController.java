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
  private final com.azizul.asenaki.local.LocalStatusService local;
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
    model.addAttribute("incidents", local.incidents(null,false));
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
