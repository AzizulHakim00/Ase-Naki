package com.azizul.asenaki.local;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Getter @Setter @NoArgsConstructor
public class ProbeDevice {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  private Long ownerId;
  private Long areaId;
  private String name;
  @Column(unique=true,length=64) private String tokenHash;
  private boolean revoked;
  private boolean demonstration;
  private Instant createdAt;
  private Instant lastContact;
  private Instant latestObservedAt;
  private Integer successfulChecks;
  private Integer totalChecks;
}
