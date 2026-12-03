package com.azizul.asenaki;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.hamcrest.Matchers.containsString;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class DemoAccessTest {
  @Autowired WebApplicationContext context;
  MockMvc mvc;
  @BeforeEach void setup() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }
  @Test void loginPageOffersBothDemoAccounts() throws Exception {
    mvc.perform(get("/login")).andExpect(status().isOk())
        .andExpect(content().string(containsString("Demo user")))
        .andExpect(content().string(containsString("Demo admin")));
  }
  @Test void bothDemoPasswordsAuthenticateNormally() throws Exception {
    for (String[] account : new String[][] {
        {"showcase.user@asenaki.bd", "DemoUser123!"},
        {"showcase.admin@asenaki.bd", "DemoAdmin123!"}}) {
      mvc.perform(post("/login").with(csrf()).param("email", account[0]).param("password", account[1]))
          .andExpect(redirectedUrl("/"));
    }
  }
  @Test void demoAdminCanPreviewButCannotChangeData() throws Exception {
    mvc.perform(get("/admin").with(user("showcase.admin@asenaki.bd").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.not(containsString(">admin@asenaki.bd<"))));
    for (String path : new String[] {"/admin/users/1/toggle", "/admin/reports/1/visibility",
        "/admin/notices/collect", "/reports/add", "/assistant"}) {
      mvc.perform(post(path).with(user("showcase.admin@asenaki.bd").roles("ADMIN")).with(csrf()))
          .andExpect(status().isForbidden());
    }
  }
}
