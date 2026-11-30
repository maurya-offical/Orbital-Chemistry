package com.orbitalchemistry.service;

import com.orbitalchemistry.model.User;
import com.orbitalchemistry.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates (or promotes) the first admin at startup. Signup can never create admins. */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder,
                       @Value("${app.admin.email:}") String email,
                       @Value("${app.admin.password:}") String password) {
        this.users = users; this.encoder = encoder; this.email = email; this.password = password;
    }

    @Override
    public void run(String... args) {
        if (email.isBlank() || password.length() < 8) {
            log.warn("No admin created: set app.admin.email and an app.admin.password of at least 8 characters.");
            return;
        }
        String e = email.trim().toLowerCase();
        User u = users.findByEmail(e).orElseGet(() -> {
            User n = new User();
            n.setFullName("Admin");
            n.setEmail(e);
            n.setPasswordHash(encoder.encode(password));
            return n;
        });
        u.setRole("ADMIN");
        users.save(u);
        log.info("Admin account ready: {}", e);
    }
}
