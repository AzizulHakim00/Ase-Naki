package com.azizul.asenaki.local;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import com.azizul.asenaki.location.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest @Transactional
class LocalFlowTest {
 @Autowired WebApplicationContext context;
 @Autowired AreaRepository areas;
 @Autowired ReportService reports;
 @Autowired UtilityReportRepository reportRepo;
 @Autowired LocalStatusService local;
 @Autowired ProbeService probes;
 @Autowired ProbeDeviceRepository devices;
 @Autowired ProbeSampleRepository samples;
 MockMvc mvc;
 final String demo="showcase.user@asenaki.bd";
 @BeforeEach void setup(){mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();}
 ReportForm form(){var f=new ReportForm();f.setAreaId(areas.findAll().getFirst().getId());f.setUtilityType(UtilityType.ELECTRICITY);f.setStatus(UtilityStatus.UNAVAILABLE);f.setDescription("A first-hand observation for the local pilot test.");return f;}
 @Test void localPagesAndApiRenderWithProperAccess() throws Exception {
  mvc.perform(get("/local-status")).andExpect(status().isOk());
  mvc.perform(get("/api/local/status")).andExpect(status().isOk()).andExpect(jsonPath("$.freshnessMinutes").value(15));
  mvc.perform(get("/monitoring-devices")).andExpect(status().is3xxRedirection());
  mvc.perform(get("/monitoring-devices").with(user(demo))).andExpect(status().isOk());
 }
 @Test void confirmationRequiresCsrfAndDemoCannotAffectRealEvidence() throws Exception {
  var r=reports.saveReport(form(),demo);
  mvc.perform(post("/reports/"+r.getId()+"/confirm").with(user(demo)).param("status","AVAILABLE")).andExpect(status().isForbidden());
  mvc.perform(post("/reports/"+r.getId()+"/confirm").with(user(demo)).with(csrf()).param("status","AVAILABLE")).andExpect(status().is3xxRedirection());
  assertThat(local.history(r.getId())).hasSize(1);
  local.confirm(r.getId(),UtilityStatus.AVAILABLE,demo);
  assertThat(local.history(r.getId())).hasSize(1);
  assertThat(local.incidents(r.getArea().getId(),true)).anyMatch(i->i.reportIds().contains(r.getId())&&i.accounts()==1&&i.affected()==0);
  mvc.perform(post("/dashboard/follow").with(user(demo)).with(csrf()).param("areaId",r.getArea().getId().toString())).andExpect(status().is3xxRedirection());
  mvc.perform(get("/dashboard").with(user(demo))).andExpect(status().isOk()).andExpect(model().attribute("updateCount",2));
  mvc.perform(post("/dashboard/read").with(user(demo)).with(csrf())).andExpect(status().is3xxRedirection());
  mvc.perform(get("/dashboard").with(user(demo))).andExpect(model().attribute("updateCount",0));
  var real=reports.saveReport(form(),"demo@asenaki.bd");
  mvc.perform(post("/reports/"+real.getId()+"/confirm").with(user(demo)).with(csrf()).param("status","AVAILABLE")).andExpect(status().isForbidden());
 }
 @Test void textEditsDoNotRenewOldObservations(){
  var f=form();f.setObservedAt(LocalDateTime.now().minusHours(2));var r=reports.saveReport(f,demo);
  var edit=form();edit.setVersion(r.getVersion());edit.setDescription("Clarified description without another observation.");
  reports.update(r.getId(),edit,demo,false);
  assertThat(reportRepo.findById(r.getId()).orElseThrow().isExpired()).isTrue();
  var invalid=form();invalid.setObservedAt(LocalDateTime.now().plusHours(1));
  assertThatThrownBy(()->reports.saveReport(invalid,demo)).isInstanceOf(IllegalArgumentException.class);
 }
 @Test void tokensAreHashedRevocableAndScopePrivateHistory() throws Exception {
  String token=probes.enroll(demo,areas.findAll().getFirst().getId(),"Test laptop");
  var d=probes.mine(demo).getFirst();assertThat(d.getTokenHash()).isNotEqualTo(token).hasSize(64);
  String body="{\"samples\":[{\"eventId\":\"event-1\",\"observedAt\":\""+Instant.now()+"\",\"successfulChecks\":2,\"totalChecks\":2}]}";
  mvc.perform(post("/api/probes/heartbeat").header("Authorization","Bearer "+token).contentType("application/json").content(body)).andExpect(status().isNoContent());
  assertThat(samples.findTop30ByDeviceIdOrderByObservedAtDesc(d.getId())).hasSize(1);
  assertThat(probes.publicViews(null,false)).noneMatch(v->v.id().equals(d.getId()));
  assertThat(probes.publicViews(null,true)).anyMatch(v->v.id().equals(d.getId())&&v.state().contains("passing"));
  mvc.perform(get("/monitoring-devices/"+d.getId()+"/history").with(user("showcase.admin@asenaki.bd").roles("ADMIN"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/probes/heartbeat").contentType("application/json").content(body)).andExpect(status().isUnauthorized());
  probes.revoke(demo,d.getId());
  mvc.perform(post("/api/probes/heartbeat").header("Authorization","Bearer "+token).contentType("application/json").content(body)).andExpect(status().isUnauthorized());
 }
 @Test void bufferedSamplesRemainOldAndCannotOverwriteNewerState(){
  String token=probes.enroll(demo,areas.findAll().getFirst().getId(),"Buffered probe");
  var current=Instant.now().minusSeconds(10);var old=current.minusSeconds(600);
  probes.ingest("Bearer "+token,new ProbeService.Batch(List.of(new ProbeService.Sample("new",current,2,2))));
  var d=probes.mine(demo).getFirst();d.setLastContact(null);devices.saveAndFlush(d);
  probes.ingest("Bearer "+token,new ProbeService.Batch(List.of(new ProbeService.Sample("old",old,0,2),new ProbeService.Sample("new",current,2,2))));
  assertThat(probes.mine(demo).getFirst().getLatestObservedAt()).isEqualTo(current);
  assertThat(samples.findTop30ByDeviceIdOrderByObservedAtDesc(d.getId())).hasSize(2);
 }
 @Test void endpointRejectsFutureSamples() throws Exception {
  String token=probes.enroll(demo,areas.findAll().getFirst().getId(),"Clock check");
  mvc.perform(post("/api/probes/heartbeat").header("Authorization","Bearer "+token).contentType("application/json")
    .content("{\"samples\":[{\"eventId\":\"future\",\"observedAt\":\""+Instant.now().plusSeconds(3600)+"\",\"successfulChecks\":1,\"totalChecks\":2}]}"))
    .andExpect(status().isBadRequest());
 }
}
