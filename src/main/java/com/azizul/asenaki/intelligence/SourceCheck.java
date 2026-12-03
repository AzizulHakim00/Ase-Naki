package com.azizul.asenaki.intelligence;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class SourceCheck {
  @Id private String source;
  private LocalDateTime checkedAt;

  @Column(length = 300)
  private String outcome;
}
