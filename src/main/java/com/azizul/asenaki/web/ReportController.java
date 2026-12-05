package com.azizul.asenaki.web;

import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.report.ReportForm;
import com.azizul.asenaki.report.ReportService;
import com.azizul.asenaki.report.UtilityStatus;
import com.azizul.asenaki.report.UtilityType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportController {

  private final ReportService reportService;
  private final AreaRepository areaRepository;
  private final com.azizul.asenaki.local.LocalStatusService local;

  @GetMapping("/add")
  public String showForm(Model model) {
    model.addAttribute("form", new ReportForm());
    addOptions(model);
    return "reports/form";
  }

  @PostMapping("/add")
  public String submit(
      @Valid @ModelAttribute("form") ReportForm form,
      BindingResult result,
      Authentication authentication,
      Model model,
      RedirectAttributes redirectAttributes) {
    if (result.hasErrors()) {
      addOptions(model);
      return "reports/form";
    }

    try {
      var report = reportService.saveReport(form, authentication.getName());
      redirectAttributes.addFlashAttribute("success", "Your report was saved successfully.");
      return "redirect:/reports/" + report.getId();
    } catch (IllegalArgumentException exception) {
      result.rejectValue("description", "invalid", exception.getMessage());
      addOptions(model);
      return "reports/form";
    }
  }

  @GetMapping("/{id}")
  public String details(@PathVariable Long id, Model model, Authentication auth) {
    var report = reportService.getReport(id);
    if (report.isHidden() && (auth == null || !admin(auth)
        || !reportService.canManage(report, auth.getName(), true)))
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.NOT_FOUND);
    model.addAttribute(
        "canManage", auth != null && reportService.canManage(report, auth.getName(), admin(auth)));
    model.addAttribute("report", report);
    model.addAttribute("observations", local.history(id));
    return "reports/details";
  }

  @GetMapping("/{id}/edit")
  public String edit(@PathVariable Long id, Authentication auth, Model model) {
    var report = reportService.getReport(id);
    if (!reportService.canManage(report, auth.getName(), admin(auth)))
      throw new org.springframework.security.access.AccessDeniedException("Ownership required");
    var form = new ReportForm();
    form.setAreaId(report.getArea().getId());
    form.setUtilityType(report.getUtilityType());
    form.setStatus(report.getStatus());
    form.setDescription(report.getDescription());
    form.setProvider(report.getProvider());
    form.setVersion(report.getVersion());
    form.setObservedAt(report.getEffectiveObservedAt());
    model.addAttribute("form", form);
    model.addAttribute("reportId", id);
    addOptions(model);
    return "reports/form";
  }

  @PostMapping("/{id}/edit")
  public String update(
      @PathVariable Long id,
      @Valid @ModelAttribute("form") ReportForm form,
      BindingResult errors,
      Authentication auth,
      Model model) {
    if (!reportService.canManage(reportService.getReport(id), auth.getName(), admin(auth)))
      throw new org.springframework.security.access.AccessDeniedException("Ownership required");
    if (!errors.hasErrors())
      try {
        reportService.update(id, form, auth.getName(), admin(auth));
        return "redirect:/reports/" + id;
      } catch (IllegalArgumentException ex) {
        errors.rejectValue("description", "invalid", ex.getMessage());
      }
    model.addAttribute("reportId", id);
    addOptions(model);
    return "reports/form";
  }

  @PostMapping("/{id}/delete")
  public String delete(@PathVariable Long id, Authentication auth) {
    reportService.delete(id, auth.getName(), admin(auth));
    return "redirect:/dashboard";
  }

  static boolean admin(Authentication auth) {
    return auth != null
        && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
  }

  private void addOptions(Model model) {
    model.addAttribute("areas", areaRepository.findAllByOrderByNameAsc());
    model.addAttribute("utilities", UtilityType.values());
    model.addAttribute("statuses", UtilityStatus.values());
  }
}
