package com.azizul.asenaki.intelligence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.azizul.asenaki.monitoring.MonitoringQueryService;
import com.azizul.asenaki.report.ReportService;
import com.azizul.asenaki.user.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class InvestigationServiceTest {
  @Test
  void missingAiPreservesAnHonestUnavailableResult() {
    var ai = mock(GroqClient.class);
    var repository = mock(InvestigationRepository.class);
    var users = mock(UserService.class);
    var user = new UserAccount();
    user.setId(7L);
    when(users.findByEmail("me")).thenReturn(user);
    when(repository.findTop10ByUserIdOrderByCreatedAtDesc(anyLong()))
        .thenReturn(java.util.List.of());
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    when(ai.call(anyList(), any())).thenThrow(new IllegalStateException());
    var service =
        new InvestigationService(
            ai,
            mock(ReportService.class),
            mock(EvidenceRepository.class),
            mock(MonitoringQueryService.class),
            repository,
            users, mock(com.azizul.asenaki.local.LocalStatusService.class));
    var run = service.investigate("Is there an outage?", 1L, "me");
    assertThat(run.isAiAvailable()).isFalse();
    assertThat(run.getAnswer()).contains("unverified");
    assertThatThrownBy(() -> service.investigate("Check again please", 1L, "me"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void modelCannotPublishAnAnswerWithoutConsultingTools() {
    var ai = mock(GroqClient.class);
    var repo = mock(InvestigationRepository.class);
    var users = mock(UserService.class);
    var u = new UserAccount();
    u.setId(1L);
    when(users.findByEmail("me")).thenReturn(u);
    when(repo.findTop10ByUserIdOrderByCreatedAtDesc(anyLong())).thenReturn(java.util.List.of());
    when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(ai.call(anyList(), any()))
        .thenReturn(
            JsonMapper.builder()
                .build()
                .readTree("{\"content\":\"Power is definitely restored\"}"));
    var service =
        new InvestigationService(
            ai,
            mock(ReportService.class),
            mock(EvidenceRepository.class),
            mock(MonitoringQueryService.class),
            repo,
            users, mock(com.azizul.asenaki.local.LocalStatusService.class));
    assertThat(service.investigate("What is happening?", 1L, "me").getAnswer())
        .doesNotContain("definitely restored");
  }
  @Test
  void expiredLocalEvidenceInvalidatesCachedAnswer() {
    var ai=mock(GroqClient.class); var history=mock(InvestigationRepository.class);
    var users=mock(UserService.class); var local=mock(com.azizul.asenaki.local.LocalStatusService.class);
    var u=new UserAccount();u.setId(1L);when(users.findByEmail("me")).thenReturn(u);
    var now=java.time.LocalDateTime.now();
    var fresh=new com.azizul.asenaki.local.LocalStatusService.Incident("key","Area","Working reported — unverified",1,1,0,now.minusMinutes(14),now.plusMinutes(1),java.util.List.of(1L));
    var expired=new com.azizul.asenaki.local.LocalStatusService.Incident("key","Area","Unknown — no fresh evidence",0,0,0,null,null,java.util.List.of(1L));
    var cached=new Investigation();cached.setAiAvailable(true);cached.setCreatedAt(now.minusMinutes(1));cached.setAreaId(1L);cached.setQuestion("Current conditions?");
    cached.setLocalEvidenceFingerprint(com.azizul.asenaki.local.ProbeService.hash(java.util.List.of(fresh).toString()));
    when(local.incidents(1L,false)).thenReturn(java.util.List.of(expired));
    when(history.findTop10ByUserIdOrderByCreatedAtDesc(1L)).thenReturn(java.util.List.of(cached));
    when(history.save(any())).thenAnswer(i->i.getArgument(0));
    when(ai.call(anyList(),any())).thenThrow(new IllegalStateException());
    var service=new InvestigationService(ai,mock(ReportService.class),mock(EvidenceRepository.class),mock(MonitoringQueryService.class),history,users,local);
    assertThat(service.investigate("Current conditions?",1L,"me")).isNotSameAs(cached);
    verify(ai).call(anyList(),any());
  }
}
