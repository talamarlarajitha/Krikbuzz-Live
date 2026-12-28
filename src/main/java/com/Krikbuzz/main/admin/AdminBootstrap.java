package com.Krikbuzz.main.admin;

import com.Krikbuzz.main.user.User;
import com.Krikbuzz.main.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Secure admin setup. Normal signup always creates FAN accounts.
 * The admin is defined only through server environment variables:
 *   ADMIN_EMAIL    - account to make ADMIN (required)
 *   ADMIN_PASSWORD - used only when that account does not exist yet
 *   ADMIN_NAME     - optional display name for a newly created admin
 * Existing accounts keep their password and data; only the role changes.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${admin.email:${ADMIN_EMAIL:}}") String adminEmail,
            @Value("${admin.password:${ADMIN_PASSWORD:}}") String adminPassword,
            @Value("${admin.name:${ADMIN_NAME:Admin}}") String adminName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
        this.adminName = adminName == null || adminName.isBlank() ? "Admin" : adminName.trim();
    }

    @Override
    public void run(ApplicationArguments args) {

        if (adminEmail.isBlank()) {
            log.info("ADMIN_EMAIL not set; skipping admin setup");
            return;
        }

        User user = userRepository.findFirstByEmailIgnoreCase(adminEmail).orElse(null);

        if (user != null) {
            if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
                user.setRole("ADMIN");
                userRepository.save(user);
                log.info("Promoted existing account to ADMIN");
            }
            return;
        }

        if (adminPassword.length() < 8) {
            log.warn("ADMIN_PASSWORD missing or shorter than 8 characters; admin not created");
            return;
        }

        User admin = new User();
        admin.setName(adminName);
        admin.setEmail(adminEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole("ADMIN");
        userRepository.save(admin);
        log.info("Created ADMIN account from environment");
    }
}
