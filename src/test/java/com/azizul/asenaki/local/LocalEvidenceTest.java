package com.azizul.asenaki.local;
import static org.assertj.core.api.Assertions.*;
import com.azizul.asenaki.report.UtilityStatus;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
class LocalEvidenceTest {
 final LocalDateTime now=LocalDateTime.of(2026,12,5,15,0);
 LocalEvidence.Signal signal(long account,UtilityStatus status,int age){return new LocalEvidence.Signal(account,status,now.minusMinutes(age),1L);}
 @Test void expiredAndFutureEvidenceIsUnknown(){
  var value=LocalEvidence.assess(List.of(signal(1,UtilityStatus.UNAVAILABLE,16),signal(2,UtilityStatus.AVAILABLE,-1)),now);
  assertThat(value.accounts()).isZero();assertThat(value.state()).startsWith("Unknown");
 }
 @Test void repeatedReportsFromOneAccountDoNotCorroborate(){
  var value=LocalEvidence.assess(List.of(signal(1,UtilityStatus.UNAVAILABLE,1),signal(1,UtilityStatus.UNAVAILABLE,2),signal(1,UtilityStatus.UNAVAILABLE,3)),now);
  assertThat(value.accounts()).isEqualTo(1);assertThat(value.state()).isEqualTo("Suspected disruption");
 }
 @Test void threeDistinctAffectedAccountsCorroborate(){
  var value=LocalEvidence.assess(List.of(signal(1,UtilityStatus.UNAVAILABLE,1),signal(2,UtilityStatus.UNAVAILABLE,2),signal(3,UtilityStatus.UNAVAILABLE,3)),now);
  assertThat(value.state()).startsWith("Corroborated");assertThat(value.affected()).isEqualTo(3);
 }
 @Test void latestAccountObservationWinsAndRestorationNeedsMultipleAccounts(){
  var list=List.of(signal(1,UtilityStatus.UNAVAILABLE,10),signal(1,UtilityStatus.AVAILABLE,1),signal(2,UtilityStatus.UNAVAILABLE,9),signal(2,UtilityStatus.AVAILABLE,2));
  var value=LocalEvidence.assess(list,now);
  assertThat(value.accounts()).isEqualTo(2);assertThat(value.affected()).isZero();assertThat(value.state()).startsWith("Restoration reported");
 }
 @Test void mixedObservationsStayConflicting(){
  assertThat(LocalEvidence.assess(List.of(signal(1,UtilityStatus.AVAILABLE,1),signal(2,UtilityStatus.UNAVAILABLE,2)),now).state()).startsWith("Conflicting");
 }
 @Test void deviceSilenceDoesNotEstablishElectricityLoss(){
  var at=Instant.parse("2026-12-05T09:00:00Z");
  var d=new ProbeDevice();d.setCreatedAt(at.minusSeconds(3600));d.setLatestObservedAt(at.minusSeconds(200));d.setSuccessfulChecks(0);d.setTotalChecks(2);
  assertThat(ProbeService.state(d,at)).isEqualTo("Device unreachable — power and internet undetermined");
 }
}
