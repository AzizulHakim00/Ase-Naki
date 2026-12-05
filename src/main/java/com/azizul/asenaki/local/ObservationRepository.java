package com.azizul.asenaki.local;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ObservationRepository extends JpaRepository<Observation,Long> {
  List<Observation> findTop2000ByObservedAtAfterOrderByObservedAtDesc(LocalDateTime since);
  List<Observation> findTop30ByReportIdOrderByObservedAtDesc(Long id);
  boolean existsByReportIdAndUserIdAndObservedAtAfter(Long report,Long user,LocalDateTime since);
}
