package com.azizul.asenaki.monitoring;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MonitoringScheduler {
  private static final Logger log = LoggerFactory.getLogger(MonitoringScheduler.class);
  private final MonitoringRefreshService refresh;

  @Scheduled(fixedDelayString = "${app.monitoring.poll-ms:300000}",
      initialDelayString = "${app.monitoring.initial-delay-ms:20000}")
  public void collect() {
    try { refresh.refreshIfDue(); }
    catch (RuntimeException failure) { log.warn("Monitoring collection will retry: {}", failure.getClass().getSimpleName()); }
  }
}
