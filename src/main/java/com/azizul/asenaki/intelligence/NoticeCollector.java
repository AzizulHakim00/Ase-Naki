package com.azizul.asenaki.intelligence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NoticeCollector {
  private final EvidenceRepository evidence;
  private final GroqClient ai;
  private final SourceCheckRepository checks;
  private final Map<String, String> sources =
      Map.of(
          "Titas",
          "https://titasgas.gov.bd/pages/notices",
          "DESCO",
          "https://desco.gov.bd/pages/notices",
          "WASA",
          "https://dwasa.org.bd/pages/notices");
  private final Map<String, String> health = new java.util.concurrent.ConcurrentHashMap<>();

  public Map<String, String> health() {
    var result = new java.util.TreeMap<String, String>();
    for (var check : checks.findAll())
      result.put(check.getSource(), check.getOutcome() + " · " + check.getCheckedAt());
    return result;
  }

  @org.springframework.beans.factory.annotation.Value("${app.collection.enabled:false}")
  private boolean enabled;

  @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3600000, initialDelay = 120000)
  public void scheduledCollect() {
    if (enabled) collect();
  }

  public synchronized void collect() {
    for (var source : sources.entrySet()) {
      var check = checks.findById(source.getKey()).orElseGet(SourceCheck::new);
      if (check.getCheckedAt() != null
          && check.getCheckedAt().isAfter(LocalDateTime.now().minusMinutes(30))) continue;
      check.setSource(source.getKey());
      check.setCheckedAt(LocalDateTime.now());
      check.setOutcome("Collection started");
      checks.save(check);
      try {
        var page =
            Jsoup.connect(source.getValue())
                .timeout(12000)
                .maxBodySize(1500000)
                .followRedirects(false)
                .userAgent("AseNaki/1.0 community utility notice monitor")
                .get();
        int count = 0;
        for (var link : page.select("a[href*='/pages/notices/']")) {
          String url = link.absUrl("href"), title = link.text().strip();
          if (!java.net
                  .URI
                  .create(url)
                  .getHost()
                  .equals(java.net.URI.create(source.getValue()).getHost())
              || !relevant(title)) continue;
          String hash =
              HexFormat.of()
                  .formatHex(
                      MessageDigest.getInstance("SHA-256")
                          .digest((url + title).getBytes(StandardCharsets.UTF_8)));
          if (evidence.existsByFingerprint(hash)) continue;
          var detail =
              Jsoup.connect(url).timeout(12000).maxBodySize(1500000).followRedirects(false).get();
          detail.select("script,style,nav,header,footer").remove();
          String text = detail.body().text();
          if (text.length() > 10000) text = text.substring(0, 10000);
          var item = new SourceEvidence();
          item.setUrl(url);
          item.setTitle(title.substring(0, Math.min(500, title.length())));
          item.setExcerpt(text);
          item.setFingerprint(hash);
          item.setFetchedAt(LocalDateTime.now());
          if (ai.configured())
            try {
              String extracted = ai.extract(title, text);
              item.setExtraction(extracted.substring(0, Math.min(extracted.length(), 6000)));
            } catch (Exception ignored) {
            }
          evidence.save(item);
          if (++count >= 3) break;
        }
        health.put(source.getKey(), "Checked " + LocalDateTime.now() + "; new notices: " + count);
      } catch (Exception ex) {
        health.put(
            source.getKey(),
            "Unavailable at " + LocalDateTime.now() + "; retained previous evidence");
      }
      check.setOutcome(health.getOrDefault(source.getKey(), "Unknown"));
      checks.save(check);
    }
  }

  boolean relevant(String title) {
    return title.matches("(?is).*(সরবরাহ|স্বল্পচাপ|লোডশেড|বিভ্রাট|shutdown|outage|interruption).*");
  }
}
