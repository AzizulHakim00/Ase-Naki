package com.azizul.asenaki.local;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;
@Entity @Getter @Setter @NoArgsConstructor
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"deviceId","eventId"}),indexes=@Index(columnList="observedAt"))
public class ProbeSample {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 private Long deviceId;
 private String eventId;
 private Instant observedAt;
 private int successfulChecks;
 private int totalChecks;
}
