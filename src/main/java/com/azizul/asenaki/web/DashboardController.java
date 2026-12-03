package com.azizul.asenaki.web;

import com.azizul.asenaki.location.*;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class DashboardController {
  private final UserService users;
  private final UserRepository userRepo;
  private final UtilityReportRepository reports;
  private final AreaRepository areas;
  private final ReportFlagRepository flags;

  @GetMapping("/dashboard")
  @Transactional(readOnly = true)
  public String dashboard(Authentication auth, Model model) {
    var u = users.findByEmail(auth.getName());
    model.addAttribute("account", u);
    model.addAttribute("areas", areas.findAllByOrderByNameAsc());
    model.addAttribute(
        "mine",
        reports
            .findAll(
                (root, q, cb) -> cb.equal(root.get("reporter").get("id"), u.getId()),
                org.springframework.data.domain.PageRequest.of(
                    0, 50, org.springframework.data.domain.Sort.by("reportedAt").descending()))
            .getContent());
    var since =
        u.getNotificationsReadAt() == null
            ? LocalDateTime.now().minusDays(7)
            : u.getNotificationsReadAt();
    model.addAttribute(
        "notifications",
        reports
            .findAll(
                (root, q, cb) ->
                    cb.and(
                        cb.isFalse(root.get("hidden")),
                        root.get("area")
                            .get("id")
                            .in(
                                u.getFollowedAreas().isEmpty()
                                    ? java.util.Set.of(-1L)
                                    : u.getFollowedAreas()),
                        cb.greaterThan(root.get("updatedAt"), since)),
                org.springframework.data.domain.PageRequest.of(
                    0, 30, org.springframework.data.domain.Sort.by("updatedAt").descending()))
            .getContent());
    return "dashboard";
  }

  @PostMapping("/dashboard/follow")
  @Transactional
  public String follow(@RequestParam Long areaId, Authentication auth) {
    areas.findById(areaId).orElseThrow();
    var u = users.findByEmail(auth.getName());
    if (!u.getFollowedAreas().remove(areaId)) u.getFollowedAreas().add(areaId);
    userRepo.save(u);
    return "redirect:/dashboard";
  }

  @PostMapping("/dashboard/read")
  @Transactional
  public String read(Authentication auth) {
    var u = users.findByEmail(auth.getName());
    u.setNotificationsReadAt(LocalDateTime.now());
    userRepo.save(u);
    return "redirect:/dashboard";
  }

  @GetMapping("/admin")
  public String admin(Model model, Authentication auth) {
    if (com.azizul.asenaki.config.DemoAccountsSeeder.ADMIN_EMAIL.equalsIgnoreCase(auth.getName())) {
      model.addAttribute("flags", java.util.List.of());
      model.addAttribute("users", java.util.stream.Stream.of(
          com.azizul.asenaki.config.DemoAccountsSeeder.USER_EMAIL,
          com.azizul.asenaki.config.DemoAccountsSeeder.ADMIN_EMAIL)
          .map(userRepo::findByEmailIgnoreCase).flatMap(java.util.Optional::stream).toList());
      model.addAttribute("reports", reports.findAll((r,q,cb) -> cb.and(
          cb.isFalse(r.get("hidden")), cb.equal(r.get("reporter").get("email"),
          com.azizul.asenaki.config.DemoAccountsSeeder.USER_EMAIL)),
          org.springframework.data.domain.PageRequest.of(0,100)).getContent());
      return "admin";
    }
    model.addAttribute(
        "flags",
        flags.findAll(org.springframework.data.domain.PageRequest.of(0, 100)).getContent());
    model.addAttribute(
        "users",
        userRepo.findAll(org.springframework.data.domain.PageRequest.of(0, 100)).getContent());
    model.addAttribute(
        "reports",
        reports
            .findAll(
                org.springframework.data.domain.PageRequest.of(
                    0, 100, org.springframework.data.domain.Sort.by("reportedAt").descending()))
            .getContent());
    return "admin";
  }

  @PostMapping("/reports/{id}/flag")
  public String flag(@PathVariable Long id, @RequestParam String reason, Authentication auth) {
    reports.findById(id).orElseThrow();
    var u = users.findByEmail(auth.getName());
    if (reason == null || reason.strip().length() < 5 || reason.length() > 300)
      throw new IllegalArgumentException("Please give a reason of 5–300 characters.");
    if (!flags.existsByReportIdAndUserId(id, u.getId())) {
      var f = new ReportFlag();
      f.setReportId(id);
      f.setUserId(u.getId());
      f.setReason(reason.strip());
      f.setCreatedAt(LocalDateTime.now());
      flags.save(f);
    }
    return "redirect:/reports/" + id;
  }

  @PostMapping("/admin/users/{id}/toggle")
  @Transactional
  public String toggle(@PathVariable Long id, Authentication auth) {
    var u = userRepo.findById(id).orElseThrow();
    if (u.getRole() == UserRole.ADMIN)
      throw new IllegalArgumentException("Administrator accounts cannot be disabled here.");
    u.setEnabled(!u.isEnabled());
    userRepo.save(u);
    return "redirect:/admin";
  }

  @PostMapping("/admin/reports/{id}/visibility")
  @Transactional
  public String visibility(@PathVariable Long id) {
    var report = reports.findById(id).orElseThrow();
    report.setHidden(!report.isHidden());
    reports.save(report);
    return "redirect:/admin";
  }
}
