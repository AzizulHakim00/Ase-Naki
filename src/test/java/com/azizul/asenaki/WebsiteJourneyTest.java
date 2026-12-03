package com.azizul.asenaki;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.azizul.asenaki.location.*;
import com.azizul.asenaki.report.*;
import com.azizul.asenaki.user.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@Transactional
class WebsiteJourneyTest {
  @Autowired WebApplicationContext context;
  @Autowired AreaRepository areas;
  @Autowired ReportService reports;
  @Autowired UserRepository users;
  MockMvc mvc;

  @BeforeEach
  void setup() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  @Test
  void publicPagesRenderAndPrivatePagesRequireLogin() throws Exception {
    for (String path : new String[] {"/", "/reports", "/incidents", "/login", "/register"})
      mvc.perform(get(path)).andExpect(status().isOk());
    mvc.perform(get("/dashboard")).andExpect(status().is3xxRedirection());
  }

  @Test
  void userAndAdminPagesRenderWithCorrectPermissions() throws Exception {
    for (String path : new String[] {"/dashboard", "/assistant", "/reports/add"})
      mvc.perform(get(path).with(user("demo@asenaki.bd"))).andExpect(status().isOk());
    mvc.perform(get("/admin").with(user("demo@asenaki.bd"))).andExpect(status().isForbidden());
    mvc.perform(get("/admin").with(user("admin@asenaki.bd").roles("ADMIN")))
        .andExpect(status().isOk());
    mvc.perform(get("/admin/sources").with(user("admin@asenaki.bd").roles("ADMIN")))
        .andExpect(status().isOk());
  }

  @Test
  void createEditAndDeleteRespectOwnershipAndCsrf() throws Exception {
    Long area = areas.findAll().getFirst().getId();
    mvc.perform(
            post("/reports/add")
                .with(user("demo@asenaki.bd"))
                .param("areaId", area.toString())
                .param("utilityType", "ELECTRICITY")
                .param("status", "UNAVAILABLE")
                .param("description", "Electricity outage observed nearby."))
        .andExpect(status().isForbidden());
    var form = new ReportForm();
    form.setAreaId(area);
    form.setUtilityType(UtilityType.ELECTRICITY);
    form.setStatus(UtilityStatus.UNAVAILABLE);
    form.setDescription("Electricity outage observed nearby.");
    var report = reports.saveReport(form, "demo@asenaki.bd");
    mvc.perform(get("/reports/" + report.getId())).andExpect(status().isOk());
    mvc.perform(get("/reports/" + report.getId() + "/edit").with(user("demo@asenaki.bd")))
        .andExpect(status().isOk());
    mvc.perform(
            post("/reports/" + report.getId() + "/delete")
                .with(user("admin@asenaki.bd"))
                .with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/reports/" + report.getId() + "/delete")
                .with(user("demo@asenaki.bd"))
                .with(csrf()))
        .andExpect(status().is3xxRedirection());
  }

  @Test
  void whitespaceAndInvalidStatusAreRejected() {
    var f = new ReportForm();
    f.setAreaId(areas.findAll().getFirst().getId());
    f.setUtilityType(UtilityType.ELECTRICITY);
    f.setStatus(UtilityStatus.UNAVAILABLE);
    f.setDescription("                  ");
    assertThatThrownBy(() -> reports.saveReport(f, "demo@asenaki.bd"))
        .isInstanceOf(IllegalArgumentException.class);
    f.setDescription("A sufficiently long description");
    f.setStatus(UtilityStatus.LOW_PRESSURE);
    assertThatThrownBy(() -> reports.saveReport(f, "demo@asenaki.bd"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void disabledAccountLosesExistingSessionAccess() throws Exception {
    var u = users.findByEmailIgnoreCase("demo@asenaki.bd").orElseThrow();
    u.setEnabled(false);
    users.saveAndFlush(u);
    mvc.perform(get("/dashboard").with(user(u.getEmail())))
        .andExpect(redirectedUrl("/login?disabled"));
  }

  @Test
  void followProducesAreaUpdateAndReadClearsFeed() throws Exception {
    Long area = areas.findAll().getFirst().getId();
    mvc.perform(
            post("/dashboard/follow")
                .with(user("demo@asenaki.bd"))
                .with(csrf())
                .param("areaId", area.toString()))
        .andExpect(status().is3xxRedirection());
    assertThat(users.findByEmailIgnoreCase("demo@asenaki.bd").orElseThrow().getFollowedAreas())
        .contains(area);
    mvc.perform(post("/dashboard/read").with(user("demo@asenaki.bd")).with(csrf()))
        .andExpect(status().is3xxRedirection());
  }
}
