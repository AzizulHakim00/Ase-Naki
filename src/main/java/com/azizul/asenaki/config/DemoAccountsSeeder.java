package com.azizul.asenaki.config;

import com.azizul.asenaki.user.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(100)
@RequiredArgsConstructor
public class DemoAccountsSeeder implements CommandLineRunner {
  public static final String USER_EMAIL = "showcase.user@asenaki.bd";
  public static final String ADMIN_EMAIL = "showcase.admin@asenaki.bd";
  public static boolean isDemo(String email) {
    return USER_EMAIL.equalsIgnoreCase(email) || ADMIN_EMAIL.equalsIgnoreCase(email);
  }

  private final UserRepository users;
  private final PasswordEncoder passwords;

  @Override
  public void run(String... args) {
    seed(USER_EMAIL, "DemoUser123!", "Demo User", "01700000991", UserRole.USER);
    seed(ADMIN_EMAIL, "DemoAdmin123!", "Demo Administrator", "01700000992", UserRole.ADMIN);
  }

  private void seed(String email, String password, String name, String phone, UserRole role) {
    UserAccount account = users.findByEmailIgnoreCase(email).orElseGet(UserAccount::new);
    account.setName(name);
    account.setEmail(email);
    account.setRole(role);
    account.setEnabled(true);
    if (account.getPassword() == null || !passwords.matches(password, account.getPassword())) {
      account.setPassword(passwords.encode(password));
    }
    if (account.getProfile() == null) {
      UserProfile profile = new UserProfile();
      profile.setPhone(phone);
      profile.setAddress("Demonstration account");
      account.setProfile(profile);
    }
    users.save(account);
  }
}
