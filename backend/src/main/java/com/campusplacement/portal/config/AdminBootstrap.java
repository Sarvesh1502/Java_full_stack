package com.campusplacement.portal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.entity.Role;
import com.campusplacement.portal.entity.User;
import com.campusplacement.portal.repository.UserRepository;

/**
 * Creates the first TPO (placement officer) account at startup, because public
 * registration can only create STUDENT accounts.
 *
 * Reads TPO_ADMIN_EMAIL and TPO_ADMIN_PASSWORD (see application.properties).
 * It never overwrites an existing account and never logs the password. If the
 * variables are not set, nothing happens.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            if (!userRepository.existsByRole(Role.TPO)) {
                log.warn("No TPO account exists and TPO_ADMIN_EMAIL / TPO_ADMIN_PASSWORD are not set. "
                        + "Set them to create the first placement-officer login.");
            }
            return;
        }
        String email = adminEmail.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.info("TPO bootstrap: account {} already exists, leaving it unchanged.", email);
            return;
        }
        if (adminPassword.length() < 8) {
            log.warn("TPO bootstrap skipped: TPO_ADMIN_PASSWORD must be at least 8 characters.");
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(adminPassword));
        user.setRole(Role.TPO);
        userRepository.save(user);
        log.info("TPO bootstrap: created placement-officer account {}", email);
    }

}
