package com.azizul.asenaki.local;
import com.azizul.asenaki.report.UtilityStatus;
import java.time.LocalDateTime;
import java.util.*;

public final class LocalEvidence {
  public record Signal(Long account, UtilityStatus status, LocalDateTime at, Long reportId) {}
  public record Assessment(String state, int accounts, int working, int affected, LocalDateTime newest, LocalDateTime expiresAt) {}
  public static Assessment assess(List<Signal> signals, LocalDateTime now) {
    var latest = new HashMap<Long,Signal>();
    for (var s : signals) {
      if (s.at()==null || s.at().isAfter(now) || !s.at().isAfter(now.minusMinutes(15))) continue;
      latest.merge(s.account(),s,(a,b)->b.at().isAfter(a.at())?b:a);
    }
    int working=(int)latest.values().stream().filter(s->s.status()==UtilityStatus.AVAILABLE).count();
    int affected=latest.size()-working;
    var newest=latest.values().stream().map(Signal::at).max(LocalDateTime::compareTo).orElse(null);
    boolean previousIssue=signals.stream().anyMatch(s->s.status()!=UtilityStatus.AVAILABLE && s.at()!=null && !s.at().isAfter(now) && s.at().isAfter(now.minusHours(24)));
    String state=latest.isEmpty()?"Unknown — no fresh evidence":working>0&&affected>0?"Conflicting observations":affected>=3?"Corroborated community disruption":affected>0?"Suspected disruption":previousIssue&&working>=2?"Restoration reported by multiple accounts":"Working reported — unverified";
    return new Assessment(state,latest.size(),working,affected,newest,newest==null?null:newest.plusMinutes(15));
  }
}
