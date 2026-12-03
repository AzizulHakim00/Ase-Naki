package com.azizul.asenaki.intelligence;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceRepository extends JpaRepository<SourceEvidence, Long> {
  boolean existsByFingerprint(String hash);

  List<SourceEvidence> findTop30ByOrderByFetchedAtDesc();
}
