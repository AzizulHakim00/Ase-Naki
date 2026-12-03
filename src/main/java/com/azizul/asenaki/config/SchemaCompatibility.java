package com.azizul.asenaki.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("prod")
@RequiredArgsConstructor
public class SchemaCompatibility {
  private final JdbcTemplate jdbc;

  @Bean
  @Order(-100)
  CommandLineRunner upgradeEvidenceSchema() {
    return args -> {
      jdbc.execute("ALTER TABLE app_report_files ALTER COLUMN file_data DROP NOT NULL");
      jdbc.update("UPDATE app_reports SET version=0 WHERE version IS NULL");
      jdbc.update("UPDATE app_reports SET hidden=false WHERE hidden IS NULL");
    };
  }
}
