package com.azizul.asenaki.intelligence;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class SourceEvidence {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(unique = true, length = 64)
  private String fingerprint;

  @Column(length = 2000)
  private String url;

  @Column(length = 500)
  private String title;

  @Column(length = 12000)
  private String excerpt;

  @Column(length = 6000)
  private String extraction;

  private LocalDateTime fetchedAt;
  private boolean reviewed;
}
