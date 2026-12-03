package com.azizul.asenaki.report;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"reportId", "userId"}))
public class ReportFlag {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long reportId;
  private Long userId;

  @Column(length = 300)
  private String reason;

  private LocalDateTime createdAt;
}
