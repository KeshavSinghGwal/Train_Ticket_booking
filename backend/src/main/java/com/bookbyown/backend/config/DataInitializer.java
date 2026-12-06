package com.bookbyown.backend.config;

import com.bookbyown.backend.entity.Role;
import com.bookbyown.backend.entity.User;
import com.bookbyown.backend.repository.RoleRepository;
import com.bookbyown.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Seeds demo accounts with BCrypt-hashed passwords. Runs after Flyway migrations. */
@Component
public class DataInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;

    public DataInitializer(UserRepository users, RoleRepository roles, PasswordEncoder encoder) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Role userRole = roles.findByName("ROLE_USER").orElseGet(() -> roles.save(new Role("ROLE_USER")));
        Role adminRole = roles.findByName("ROLE_ADMIN").orElseGet(() -> roles.save(new Role("ROLE_ADMIN")));

        seed("admin@bookbyown.com", "Admin@123", "Book By Own Administrator", adminRole, true);
        seed("user@bookbyown.com", "User@1234", "Demo Passenger", userRole, true);
    }

    private void seed(String email, String rawPassword, String name, Role role, boolean verified) {
        if (users.findByEmailIgnoreCase(email).isPresent()) return;
        User user = new User();
        user.setEmail(email);
        user.setFullName(name);
        user.setPasswordHash(encoder.encode(rawPassword));
        user.setVerified(verified);
        user.getRoles().add(role);
        users.save(user);
        log.info("[DEMO ACCOUNT] {} / {}", email, rawPassword);
    }
}
