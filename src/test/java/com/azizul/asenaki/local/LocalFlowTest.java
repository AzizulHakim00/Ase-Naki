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
 @Autowired ObservationRepository observations;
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
 @Test void confirmationsDoNotMoveWhenReportContextChanges(){
  var originalArea=areas.findAll().getFirst().getId();
  var anotherArea=areas.findAll().stream().filter(a->!a.getId().equals(originalArea)).findFirst().orElseThrow().getId();
  for(String change:List.of("area","utility","provider")) {
   var f=form();f.setProvider("Context check "+change);var r=reports.saveReport(f,demo);
   local.confirm(r.getId(),UtilityStatus.AVAILABLE,"showcase.admin@asenaki.bd");
   assertThat(local.incidents(null,true)).anyMatch(i->i.reportIds().contains(r.getId())&&i.accounts()==2);
   var edit=form();edit.setVersion(r.getVersion());edit.setProvider(f.getProvider());
   if(change.equals("area")) edit.setAreaId(anotherArea);
   if(change.equals("utility")) edit.setUtilityType(UtilityType.BROADBAND);
   if(change.equals("provider")) edit.setProvider("Different provider");
   reports.update(r.getId(),edit,demo,false);
   assertThat(local.incidents(null,true)).anyMatch(i->i.reportIds().contains(r.getId())&&i.accounts()==1&&i.affected()==1);
   assertThat(local.updates(demo,Set.of(originalArea,anotherArea),LocalDateTime.now().minusMinutes(5)))
     .noneMatch(o->o.get("id").equals(r.getId()));
   assertThat(local.history(r.getId())).hasSize(1);
  }
 }
 @Test void providerCapitalizationAndSpacesDoNotDiscardConfirmations(){
  var f=form();f.setProvider("Pilot ISP");var r=reports.saveReport(f,demo);
  local.confirm(r.getId(),UtilityStatus.AVAILABLE,"showcase.admin@asenaki.bd");
  var edit=form();edit.setVersion(r.getVersion());edit.setProvider("  PILOT ISP  ");reports.update(r.getId(),edit,demo,false);
  assertThat(local.incidents(r.getArea().getId(),true)).anyMatch(i->i.reportIds().contains(r.getId())&&i.accounts()==2);
 }
 @Test void oldUnscopedConfirmationsStayInHistoryOnly(){
  var r=reports.saveReport(form(),demo);
  var old=new Observation();old.setReportId(r.getId());old.setUserId(-1L);old.setStatus(UtilityStatus.AVAILABLE);old.setObservedAt(LocalDateTime.now());observations.save(old);
  assertThat(local.incidents(null,true)).anyMatch(i->i.reportIds().contains(r.getId())&&i.accounts()==1);
  assertThat(local.history(r.getId())).hasSize(1);
 }
 @Test void expiredDeviceCannotUploadOrAppearPubliclyAndDoesNotConsumeQuota() throws Exception {
  var area=areas.findAll().getFirst().getId();String token=probes.enroll(demo,area,"Expired laptop");
  var expired=probes.mine(demo).getFirst();expired.setCreatedAt(Instant.now().minus(Duration.ofDays(91)));
  expired.setLatestObservedAt(Instant.now());expired.setSuccessfulChecks(2);expired.setTotalChecks(2);devices.saveAndFlush(expired);
  assertThat(expired.getTokenStatus()).contains("Expired");
  assertThat(ProbeService.state(expired,Instant.now())).contains("token expired");
  assertThat(probes.publicViews(null,true)).noneMatch(d->d.id().equals(expired.getId()));
  mvc.perform(post("/api/probes/heartbeat").header("Authorization","Bearer "+token).contentType("application/json")
   .content("{\"samples\":[{\"eventId\":\"expired\",\"observedAt\":\""+Instant.now()+"\",\"successfulChecks\":2,\"totalChecks\":2}]}"))
   .andExpect(status().isUnauthorized());
  for(int n=0;n<3;n++) probes.enroll(demo,area,"Current laptop "+n);
  assertThatThrownBy(()->probes.enroll(demo,area,"One too many")).isInstanceOf(IllegalArgumentException.class);
  mvc.perform(get("/monitoring-devices").with(user(demo))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Expired token")));
 }
 @Test void invalidEnrollmentKeepsFormAndExplainsRecovery() throws Exception {
  var area=areas.findAll().getFirst().getId();
  mvc.perform(post("/monitoring-devices").with(user(demo)).with(csrf()).param("areaId","-1").param("name","My laptop"))
   .andExpect(status().isOk()).andExpect(view().name("devices")).andExpect(model().attribute("deviceName","My laptop"))
   .andExpect(model().attribute("enrollmentError","Choose an available area for this device."));
  mvc.perform(post("/monitoring-devices").with(user(demo)).with(csrf()).param("areaId",area.toString()).param("name"," "))
   .andExpect(status().isOk()).andExpect(model().attribute("selectedArea",area))
   .andExpect(model().attribute("enrollmentError","Choose a device name of 1–60 characters."));
  mvc.perform(post("/monitoring-devices").with(user(demo)).with(csrf()).param("name","My laptop"))
   .andExpect(status().isOk()).andExpect(model().attributeExists("enrollmentError"));
 }
 @Test void tokenStopsExactlyAtExpiry(){
  var d=new ProbeDevice();d.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
  assertThat(d.isActiveAt(d.getExpiresAt().minusNanos(1))).isTrue();
  assertThat(d.isActiveAt(d.getExpiresAt())).isFalse();
  d.setRevoked(true);assertThat(d.isActiveAt(d.getCreatedAt())).isFalse();
 }

}
