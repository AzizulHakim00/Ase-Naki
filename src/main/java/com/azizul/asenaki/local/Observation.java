package com.azizul.asenaki.local;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import com.azizul.asenaki.report.UtilityStatus;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
@Table(indexes=@Index(columnList="reportId,observedAt"))
public class Observation {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  private Long reportId;
  private Long userId;
  @Enumerated(EnumType.STRING) private UtilityStatus status;
  private LocalDateTime observedAt;
}
