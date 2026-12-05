package com.azizul.asenaki.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http, AccountStatusFilter accountStatusFilter)
      throws Exception {
    http.authorizeHttpRequests(
            request ->
                request
                    .requestMatchers(
                        "/",
                        "/login",
                        "/register",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/actuator/health",
                        "/error",
                        "/reports",
                        "/incidents", "/local-status", "/api/local/status", "/api/local/events")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/reports/{id:[0-9]+}", "/evidence/**")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/internal/monitoring/refresh",
                        "/internal/monitoring/notices", "/api/probes/heartbeat")
                    .permitAll()
                    .requestMatchers("/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .csrf(
            csrf ->
                csrf.ignoringRequestMatchers(
                    "/internal/monitoring/refresh", "/internal/monitoring/notices", "/api/probes/heartbeat"))
        .formLogin(
            form ->
                form.loginPage("/login")
                    .usernameParameter("email")
                    .successHandler((request, response, authentication) -> {
                      String destination = DemoAccountsSeeder.ADMIN_EMAIL.equalsIgnoreCase(authentication.getName())
                          ? "/admin" : DemoAccountsSeeder.USER_EMAIL.equalsIgnoreCase(authentication.getName())
                          ? "/dashboard" : "/";
                      response.sendRedirect(destination);
                    })
                    .failureUrl("/login?error")
                    .permitAll())
        .logout(logout -> logout.logoutSuccessUrl("/?logout").permitAll())
        .rememberMe(
            remember ->
                remember
                    .key(java.util.UUID.randomUUID().toString())
                    .tokenValiditySeconds(14 * 24 * 60 * 60));

    http.addFilterAfter(
        accountStatusFilter,
        org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class);
    return http.build();
  }
}
