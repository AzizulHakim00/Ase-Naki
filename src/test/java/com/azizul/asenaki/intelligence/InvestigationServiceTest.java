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
}
