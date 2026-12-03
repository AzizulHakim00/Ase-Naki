package com.azizul.asenaki.intelligence;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestigationRepository extends JpaRepository<Investigation, Long> {
  List<Investigation> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);
}
