package com.azizul.asenaki.report;

import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.user.UserService;
import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ReportService {
  private final UtilityReportRepository reportRepository;
  private final ReportEvidenceRepository evidenceRepository;
  private final AreaRepository areaRepository;
  private final UserService userService;
  private final CloudinaryStorage storage;
  private final MediaCleanup cleanup;

  @Transactional(readOnly = true)
  public List<UtilityReport> getAllReports() {
    return search(null, null, null, "", 0).getContent();
  }

  @Transactional(readOnly = true)
  public Page<UtilityReport> search(
      Long area, UtilityType utility, UtilityStatus status, String query, int page) {
    String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
    if (q.length() > 100) q = q.substring(0, 100);
    final String text = q.replace("%", "\\%").replace("_", "\\_");
    return reportRepository.findAll(
        (root, cq, cb) -> {
          var p = new ArrayList<jakarta.persistence.criteria.Predicate>();
          p.add(cb.isFalse(root.get("hidden")));
          p.add(cb.isFalse(root.get("demonstration")));
          if (area != null) p.add(cb.equal(root.get("area").get("id"), area));
          if (utility != null) p.add(cb.equal(root.get("utilityType"), utility));
          if (status != null) p.add(cb.equal(root.get("status"), status));
          if (!text.isBlank())
            p.add(cb.like(cb.lower(root.get("description")), "%" + text + "%", '\\'));
          return cb.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
        },
        PageRequest.of(
            Math.max(0, Math.min(page, 10000)),
            12,
            Sort.by(Sort.Direction.DESC, "reportedAt", "id")));
  }

  @Transactional(readOnly = true)
  public UtilityReport getReport(Long id) {
    return reportRepository
        .findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  public boolean canManage(UtilityReport report, String email, boolean admin) {
    if (admin && com.azizul.asenaki.config.DemoAccountsSeeder.ADMIN_EMAIL.equalsIgnoreCase(email))
      return com.azizul.asenaki.config.DemoAccountsSeeder.isDemo(report.getReporter().getEmail());
    return admin
        || (email != null
            && Objects.equals(
                report.getReporter().getId(), userService.findByEmail(email).getId()));
  }

  @Transactional
  public UtilityReport saveReport(ReportForm form, String email) {
    return persist(null, form, email, false);
  }

  @Transactional
  public UtilityReport update(Long id, ReportForm form, String email, boolean admin) {
    return persist(id, form, email, admin);
  }

  private UtilityReport persist(Long id, ReportForm form, String email, boolean admin) {
    var report = id == null ? new UtilityReport() : getReport(id);
    if (id != null && !canManage(report, email, admin))
      throw new AccessDeniedException("Report ownership required");
    if (id != null && !Objects.equals(form.getVersion(), report.getVersion()))
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.CONFLICT, "This report changed. Reload before editing.");
    String desc = form.getDescription() == null ? "" : form.getDescription().strip();
    if (desc.length() < 10 || desc.length() > 500)
      throw new IllegalArgumentException(
          "Description must contain 10–500 characters after trimming.");
    var area =
        areaRepository
            .findById(form.getAreaId())
            .orElseThrow(() -> new IllegalArgumentException("Please choose a valid area."));
    if (form.getUtilityType() == null || form.getStatus() == null)
      throw new IllegalArgumentException("Choose a utility and status.");
    if (form.getStatus() == UtilityStatus.LOW_PRESSURE
        && form.getUtilityType() != UtilityType.GAS
        && form.getUtilityType() != UtilityType.WATER)
      throw new IllegalArgumentException("Low pressure applies to gas and water.");
    MultipartFile image = form.getEvidence();
    ReportEvidence fresh = null;
    if (image != null && !image.isEmpty()) {
      validateImage(image);
      fresh = storage.upload(image);
      final var uploaded = fresh;
      afterCompletion(() -> {}, () -> cleanup.remove(uploaded.getPublicId()));
    }
    if (fresh != null || form.isRemoveEvidence()) {
      for (var old : report.getEvidenceFiles()) {
        String publicId = old.getPublicId();
        afterCompletion(() -> cleanup.remove(publicId), () -> {});
      }
      report.getEvidenceFiles().clear();
    }
    if (fresh != null) report.addEvidence(fresh);
    report.setArea(area);
    report.setUtilityType(form.getUtilityType());
    report.setStatus(form.getStatus());
    report.setDescription(desc);
    report.setProvider(form.getProvider() == null ? null : form.getProvider().strip());
    if (form.getObservedAt()!=null && form.getObservedAt().isAfter(LocalDateTime.now().plusMinutes(1)))
      throw new IllegalArgumentException("Observation time cannot be in the future.");
    if (form.getObservedAt()!=null) report.setObservedAt(form.getObservedAt());
    else if (id==null) report.setObservedAt(LocalDateTime.now());
    report.setUpdatedAt(LocalDateTime.now());
    if (id == null) {
      report.setReporter(userService.findByEmail(email));
      report.setDemonstration(com.azizul.asenaki.config.DemoAccountsSeeder.isDemo(email));
      report.setReportedAt(LocalDateTime.now());
    }
    return reportRepository.saveAndFlush(report);
  }

  @Transactional
  public void delete(Long id, String email, boolean admin) {
    var report = getReport(id);
    if (!canManage(report, email, admin))
      throw new AccessDeniedException("Report ownership required");
    for (var e : report.getEvidenceFiles()) {
      String asset = e.getPublicId();
      afterCompletion(() -> cleanup.remove(asset), () -> {});
    }
    reportRepository.delete(report);
  }

  @Transactional(readOnly = true)
  public ReportEvidence getEvidence(Long id) {
    var e =
        evidenceRepository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    if (e.getReport().isHidden()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    return e;
  }

  private void validateImage(MultipartFile image) {
    if (image.getSize() > 5 * 1024 * 1024)
      throw new IllegalArgumentException("Image must be 5 MB or smaller.");
    try {
      byte[] b = image.getBytes();
      String type = image.getContentType();
      boolean valid =
          switch (type == null ? "" : type) {
            case "image/jpeg" ->
                b.length > 3 && (b[0] & 255) == 255 && (b[1] & 255) == 216 && (b[2] & 255) == 255;
            case "image/png" ->
                b.length > 8
                    && Arrays.equals(
                        Arrays.copyOf(b, 8), new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10});
            case "image/webp" ->
                b.length > 12
                    && new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII)
                        .equals("RIFF")
                    && new String(b, 8, 4, java.nio.charset.StandardCharsets.US_ASCII)
                        .equals("WEBP");
            default -> false;
          };
      if (!valid)
        throw new IllegalArgumentException("Please upload a valid JPG, PNG or WebP image.");
    } catch (java.io.IOException ex) {
      throw new IllegalArgumentException("Image could not be read.");
    }
  }

  private void afterCompletion(Runnable committed, Runnable rolledBack) {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          public void afterCompletion(int status) {
            if (status == STATUS_COMMITTED) committed.run();
            else rolledBack.run();
          }
        });
  }
}
