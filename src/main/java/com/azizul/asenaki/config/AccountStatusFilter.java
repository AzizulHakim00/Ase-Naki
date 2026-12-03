package com.azizul.asenaki.config;

import com.azizul.asenaki.user.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class AccountStatusFilter extends OncePerRequestFilter {
  private final UserRepository users;

  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
      var user = users.findByEmailIgnoreCase(auth.getName());
      if (user.isEmpty() || !user.get().isEnabled()) {
        SecurityContextHolder.clearContext();
        var session = req.getSession(false);
        if (session != null) session.invalidate();
        var cookie = new Cookie("remember-me", "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        res.addCookie(cookie);
        res.sendRedirect("/login?disabled");
        return;
      }
    }
    if (auth != null
        && DemoAccountsSeeder.ADMIN_EMAIL.equalsIgnoreCase(auth.getName())
        && !java.util.Set.of("GET", "HEAD", "OPTIONS").contains(req.getMethod())
        && !req.getServletPath().equals("/logout")) {
      res.sendError(403, "Demo administrator access is a read-only preview.");
      return;
    }
    chain.doFilter(req, res);
  }
}
