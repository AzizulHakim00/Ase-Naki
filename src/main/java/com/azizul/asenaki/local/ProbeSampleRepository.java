package com.azizul.asenaki.local;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
public interface ProbeSampleRepository extends JpaRepository<ProbeSample,Long> {
 boolean existsByDeviceIdAndEventId(Long device,String event);
 List<ProbeSample> findTop30ByDeviceIdOrderByObservedAtDesc(Long device);
 long deleteByObservedAtBefore(Instant before);
}
