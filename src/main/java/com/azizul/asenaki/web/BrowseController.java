package com.azizul.asenaki.web;

import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.report.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class BrowseController {
  private final ReportService reports;
  private final AreaRepository areas;

  @GetMapping("/reports")
  public String browse(
      @RequestParam(required = false) Long area,
      @RequestParam(required = false) UtilityType utility,
      @RequestParam(required = false) UtilityStatus status,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "0") int page,
      Model model) {
    model.addAttribute("page", reports.search(area, utility, status, q, page));
    model.addAttribute("areas", areas.findAllByOrderByNameAsc());
    model.addAttribute("utilities", UtilityType.values());
    model.addAttribute("statuses", UtilityStatus.values());
    model.addAttribute("area", area);
    model.addAttribute("utility", utility);
    model.addAttribute("status", status);
    model.addAttribute("q", q);
    return "browse";
  }
}
