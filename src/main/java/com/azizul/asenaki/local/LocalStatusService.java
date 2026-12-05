package com.azizul.asenaki.local;

import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import com.azizul.asenaki.config.DemoAccountsSeeder;
import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

@Service @RequiredArgsConstructor
public class LocalStatusService {
  private final UtilityReportRepository reports;
  private final ObservationRepository observations;
  private final UserService users;
  public record Incident(String key,String name,String state,int accounts,int working,int affected,
      LocalDateTime newest,LocalDateTime expiresAt,List<Long> reportIds) {}

  @Transactional(readOnly=true)
  public List<Incident> incidents(Long area, boolean demo) {
    var now=LocalDateTime.now();
    var rows=reports.findAll((r,q,cb)->cb.and(cb.isFalse(r.get("hidden")),cb.equal(r.get("demonstration"),demo),
        area==null?cb.conjunction():cb.equal(r.get("area").get("id"),area)),
        org.springframework.data.domain.PageRequest.of(0,1000,org.springframework.data.domain.Sort.by("reportedAt").descending())).getContent();
    var byId=new HashMap<Long,UtilityReport>();
    var signals=new LinkedHashMap<String,List<LocalEvidence.Signal>>();
    var names=new HashMap<String,String>();
    for(var r:rows) {
      byId.put(r.getId(),r);
      String key=key(r); names.put(key,r.getArea().getDisplayName()+" · "+r.getUtilityType().getLabel()+" · "+provider(r));
      signals.computeIfAbsent(key,k->new ArrayList<>()).add(new LocalEvidence.Signal(r.getReporter().getId(),r.getStatus(),r.getEffectiveObservedAt(),r.getId()));
    }
    for(var o:observations.findTop2000ByObservedAtAfterOrderByObservedAtDesc(now.minusHours(24))) {
      var r=byId.get(o.getReportId());
      if(r!=null && key(r).equals(o.getContextKey())) signals.get(key(r)).add(new LocalEvidence.Signal(o.getUserId(),o.getStatus(),o.getObservedAt(),r.getId()));
    }
    var result=new ArrayList<Incident>();
    for(var entry:signals.entrySet()) {
      var a=LocalEvidence.assess(entry.getValue(),now);
      result.add(new Incident(entry.getKey(),names.get(entry.getKey()),a.state(),a.accounts(),a.working(),a.affected(),a.newest(),a.expiresAt(),
          entry.getValue().stream().map(LocalEvidence.Signal::reportId).distinct().limit(5).toList()));
    }
    result.sort(Comparator.comparing(Incident::newest,Comparator.nullsLast(Comparator.reverseOrder())));
    return result;
  }
  private String provider(UtilityReport r) { return r.getProvider()==null||r.getProvider().isBlank()?"Unspecified provider":r.getProvider().strip().toLowerCase(Locale.ROOT); }
  private String key(UtilityReport r) { return r.getArea().getId()+":"+r.getUtilityType()+":"+provider(r); }

  @Transactional
  public boolean confirm(Long id, UtilityStatus status, String email) {
    var r=reports.findById(id).orElseThrow();
    if(r.isHidden() || r.isDemonstration()!=DemoAccountsSeeder.isDemo(email)) throw new AccessDeniedException("Use reports in your account's data group.");
    if(status==UtilityStatus.LOW_PRESSURE && r.getUtilityType()!=UtilityType.GAS && r.getUtilityType()!=UtilityType.WATER)
      throw new IllegalArgumentException("Low pressure applies to gas and water.");
    var u=users.findByEmail(email);
    if(observations.existsByReportIdAndUserIdAndObservedAtAfter(id,u.getId(),LocalDateTime.now().minusMinutes(1))) return false;
    var o=new Observation();o.setReportId(id);o.setUserId(u.getId());o.setContextKey(key(r));o.setStatus(status);o.setObservedAt(LocalDateTime.now());observations.save(o);return true;
  }
  @Transactional(readOnly=true)
  public List<Map<String,Object>> updates(String email, java.util.Set<Long> followed, LocalDateTime since) {
    if(followed.isEmpty()) return List.of();
    var result=new ArrayList<Map<String,Object>>();
    for(var o:observations.findTop2000ByObservedAtAfterOrderByObservedAtDesc(since)) {
      var r=reports.findById(o.getReportId()).orElse(null);
      if(r!=null && key(r).equals(o.getContextKey()) && !r.isHidden() && r.isDemonstration()==DemoAccountsSeeder.isDemo(email) && followed.contains(r.getArea().getId()))
        result.add(Map.of("id",r.getId(),"name",r.getArea().getName()+" · "+r.getUtilityType().getLabel(),"status",o.getStatus().getLabel(),"at",o.getObservedAt()));
      if(result.size()>=30) break;
    }
    return result;
  }
  @Transactional(readOnly=true)
  public List<Observation> history(Long report) { return observations.findTop30ByReportIdOrderByObservedAtDesc(report); }
}
