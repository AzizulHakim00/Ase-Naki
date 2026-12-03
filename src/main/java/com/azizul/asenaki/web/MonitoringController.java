package com.azizul.asenaki.web;

import com.azizul.asenaki.monitoring.MonitoringRefreshService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MonitoringController {

  private final MonitoringRefreshService refreshService;
  private final String refreshSecret;

  public MonitoringController(
      MonitoringRefreshService refreshService,
      @Value("${app.monitoring.refresh-secret:${MONITORING_REFRESH_SECRET:}}")
          String refreshSecret) {
    this.refreshService = refreshService;
    this.refreshSecret = refreshSecret == null ? "" : refreshSecret;
  }

  @org.springframework.beans.factory.annotation.Autowired
  private com.azizul.asenaki.intelligence.NoticeCollector noticeCollector;

  @PostMapping("/internal/monitoring/notices")
  public ResponseEntity<Void> notices(
      @RequestHeader(value = "X-Monitoring-Secret", required = false) String supplied) {
    if (supplied == null || !validSecret(supplied))
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    noticeCollector.collect();
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/internal/monitoring/refresh")
  public ResponseEntity<Void> refresh(
      @RequestHeader(value = "X-Monitoring-Secret", required = false) String suppliedSecret) {
    if (suppliedSecret == null || suppliedSecret.isBlank()) {
      refreshService.refreshIfDue();
      return ResponseEntity.noContent().build();
    }

    if (!validSecret(suppliedSecret)) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    refreshService.refreshAll();
    return ResponseEntity.noContent().build();
  }

  private boolean validSecret(String suppliedSecret) {
    if (refreshSecret.isBlank()) {
      return false;
    }
    return MessageDigest.isEqual(
        refreshSecret.getBytes(StandardCharsets.UTF_8),
        suppliedSecret.getBytes(StandardCharsets.UTF_8));
  }
}
