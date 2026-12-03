package com.azizul.asenaki;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.hamcrest.Matchers.containsString;

import com.azizul.asenaki.config.DemoAccountsSeeder;
import com.azizul.asenaki.location.*;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@Transactional
class DemoAccessTest {
  @Autowired WebApplicationContext context;
  @Autowired UserRepository users;
  @Autowired AreaRepository areas;
  @Autowired ReportService reports;
  @Autowired UtilityReportRepository reportRepo;
  MockMvc mvc;
  @BeforeEach void setup() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }
  @Test void loginPageOffersBothDemoAccounts() throws Exception {
    mvc.perform(get("/login")).andExpect(status().isOk())
        .andExpect(content().string(containsString("Demo user")))
        .andExpect(content().string(containsString("Demo admin")));
  }
  @Test void bothDemoPasswordsAuthenticateToTheirWorkspaces() throws Exception {
    for (String[] account : new String[][] {
        {DemoAccountsSeeder.USER_EMAIL, "DemoUser123!", "/dashboard"},
        {DemoAccountsSeeder.ADMIN_EMAIL, "DemoAdmin123!", "/admin"}}) {
      mvc.perform(post("/login").with(csrf()).param("email", account[0]).param("password", account[1]))
          .andExpect(redirectedUrl(account[2]));
    }
  }
  private UtilityReport report(String email) {
    var form = new ReportForm();
    form.setAreaId(areas.findAll().getFirst().getId());
    form.setUtilityType(UtilityType.ELECTRICITY);
    form.setStatus(UtilityStatus.UNAVAILABLE);
    form.setDescription("Demonstration outage for account workflow testing.");
    return reports.saveReport(form, email);
  }
  @Test void demoAdminCanDisableAndRestoreDemoUserButCannotChangeRealAccounts() throws Exception {
    var demo = users.findByEmailIgnoreCase(DemoAccountsSeeder.USER_EMAIL).orElseThrow();
    for (boolean enabled : new boolean[]{false, true}) {
      mvc.perform(post("/admin/users/" + demo.getId() + "/toggle")
          .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
          .andExpect(redirectedUrl("/admin"));
      assertThat(users.findById(demo.getId()).orElseThrow().isEnabled()).isEqualTo(enabled);
    }
    var other = users.findByEmailIgnoreCase("demo@asenaki.bd").orElseThrow();
    mvc.perform(post("/admin/users/" + other.getId() + "/toggle")
        .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(get("/admin").with(user(DemoAccountsSeeder.USER_EMAIL)))
        .andExpect(status().isForbidden());
  }
  @Test void demoAdminCanModerateEditAndDeleteDemoReports() throws Exception {
    var r = report(DemoAccountsSeeder.USER_EMAIL);
    for (boolean hidden : new boolean[]{true, false}) {
      mvc.perform(post("/admin/reports/" + r.getId() + "/visibility")
          .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
          .andExpect(redirectedUrl("/admin"));
      assertThat(reportRepo.findById(r.getId()).orElseThrow().isHidden()).isEqualTo(hidden);
      mvc.perform(get("/admin").with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")))
          .andExpect(content().string(containsString(r.getDescription())));
      mvc.perform(get("/reports/" + r.getId()).with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")))
          .andExpect(status().isOk());
    }
    mvc.perform(post("/reports/" + r.getId() + "/edit")
        .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf())
        .param("areaId", r.getArea().getId().toString()).param("utilityType", "ELECTRICITY")
        .param("version", r.getVersion().toString())
        .param("status", "AVAILABLE").param("description", "Demonstration electricity supply has been restored."))
        .andExpect(status().is3xxRedirection());
    assertThat(reportRepo.findById(r.getId()).orElseThrow().getStatus()).isEqualTo(UtilityStatus.AVAILABLE);
    mvc.perform(post("/reports/" + r.getId() + "/delete")
        .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
        .andExpect(status().is3xxRedirection());
    assertThat(reportRepo.existsById(r.getId())).isFalse();
  }
  @Test void demoAdminCannotModifyOrViewHiddenRealReports() throws Exception {
    var real = report("demo@asenaki.bd");
    mvc.perform(post("/admin/reports/" + real.getId() + "/visibility")
        .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(post("/reports/" + real.getId() + "/delete")
        .with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")).with(csrf()))
        .andExpect(status().isForbidden());
    real.setHidden(true); reportRepo.saveAndFlush(real);
    mvc.perform(get("/reports/" + real.getId()).with(user(DemoAccountsSeeder.ADMIN_EMAIL).roles("ADMIN")))
        .andExpect(status().isNotFound());
    assertThat(reports.canManage(real, "admin@asenaki.bd", true)).isTrue();
  }
  @Test void bothRolesCanCreateReportsAndFollowAreas() throws Exception {
    for (String email : new String[]{DemoAccountsSeeder.USER_EMAIL, DemoAccountsSeeder.ADMIN_EMAIL}) {
      String role = email.equals(DemoAccountsSeeder.ADMIN_EMAIL) ? "ADMIN" : "USER";
      mvc.perform(post("/reports/add").with(user(email).roles(role)).with(csrf())
          .param("areaId", areas.findAll().getFirst().getId().toString())
          .param("utilityType", "ELECTRICITY").param("status", "UNAVAILABLE")
          .param("description", "Demonstration report created through the normal website form."))
          .andExpect(status().is3xxRedirection());
      mvc.perform(post("/dashboard/follow").with(user(email).roles(role)).with(csrf())
          .param("areaId", areas.findAll().getFirst().getId().toString()))
          .andExpect(redirectedUrl("/dashboard"));
    }
  }
}
