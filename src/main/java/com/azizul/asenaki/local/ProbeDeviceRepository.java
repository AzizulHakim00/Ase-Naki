package com.azizul.asenaki.local;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface ProbeDeviceRepository extends JpaRepository<ProbeDevice,Long> {
 List<ProbeDevice> findByOwnerIdOrderByIdDesc(Long owner);
 List<ProbeDevice> findTop200ByRevokedFalseAndDemonstrationOrderByIdDesc(boolean demo);
 @Lock(LockModeType.PESSIMISTIC_WRITE) Optional<ProbeDevice> findByTokenHash(String hash);
}
