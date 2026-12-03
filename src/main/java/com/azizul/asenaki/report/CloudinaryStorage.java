package com.azizul.asenaki.report;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CloudinaryStorage {
  private final String cloud, key, secret;
  private final RestClient client;

  public CloudinaryStorage(
      @Value("${CLOUDINARY_CLOUD_NAME:}") String cloud,
      @Value("${CLOUDINARY_API_KEY:}") String key,
      @Value("${CLOUDINARY_API_SECRET:}") String secret) {
    this.cloud = cloud;
    this.key = key;
    this.secret = secret;
    var f = new SimpleClientHttpRequestFactory();
    f.setConnectTimeout(5000);
    f.setReadTimeout(15000);
    client = RestClient.builder().requestFactory(f).build();
  }

  public boolean configured() {
    return cloud.matches("[a-zA-Z0-9_-]+") && !key.isBlank() && !secret.isBlank();
  }

  public ReportEvidence upload(MultipartFile file) {
    if (!configured())
      throw new IllegalArgumentException(
          "Photo uploads are not configured yet. Please submit without a photo.");
    try {
      String stamp = "" + Instant.now().getEpochSecond();
      var body = new LinkedMultiValueMap<String, Object>();
      body.add("timestamp", stamp);
      body.add("api_key", key);
      body.add("signature", sign("timestamp=" + stamp));
      body.add(
          "file",
          new ByteArrayResource(file.getBytes()) {
            @Override
            public String getFilename() {
              return "evidence";
            }
          });
      var json =
          JsonMapper.builder()
              .build()
              .readTree(
                  client
                      .post()
                      .uri("https://api.cloudinary.com/v1_1/" + cloud + "/image/upload")
                      .contentType(MediaType.MULTIPART_FORM_DATA)
                      .body(body)
                      .retrieve()
                      .body(String.class));
      String url = json.path("secure_url").asText(), id = json.path("public_id").asText();
      if (!url.startsWith("https://res.cloudinary.com/" + cloud + "/") || id.isBlank())
        throw new IllegalStateException();
      var evidence = new ReportEvidence();
      evidence.setFileName("evidence");
      evidence.setContentType(file.getContentType());
      evidence.setSecureUrl(url);
      evidence.setPublicId(id);
      return evidence;
    } catch (Exception ex) {
      throw new IllegalArgumentException(
          "Photo upload failed. Please retry or submit without a photo.");
    }
  }

  public boolean delete(String id) {
    if (id == null || id.isBlank()) return true;
    try {
      String stamp = "" + Instant.now().getEpochSecond();
      var b = new LinkedMultiValueMap<String, String>();
      b.add("public_id", id);
      b.add("timestamp", stamp);
      b.add("invalidate", "true");
      b.add("api_key", key);
      b.add("signature", sign("invalidate=true&public_id=" + id + "&timestamp=" + stamp));
      client
          .post()
          .uri("https://api.cloudinary.com/v1_1/" + cloud + "/image/destroy")
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(b)
          .retrieve()
          .toBodilessEntity();
      return true;
    } catch (Exception ex) {
      return false;
    }
  }

  private String sign(String params) throws Exception {
    return HexFormat.of()
        .formatHex(
            MessageDigest.getInstance("SHA-1")
                .digest((params + secret).getBytes(StandardCharsets.UTF_8)));
  }
}
