package com.azizul.asenaki.intelligence;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Investigation {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long userId;
  private Long areaId;
  @jakarta.persistence.Column(length=64)
  private String localEvidenceFingerprint;

  @Column(length = 500)
  private String question;

  @Column(length = 6000)
  private String answer;

  @Column(length = 12000)
  private String trace;

  private LocalDateTime createdAt;
  private boolean aiAvailable;
}
