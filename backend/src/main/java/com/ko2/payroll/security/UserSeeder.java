package com.ko2.payroll.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// The two users, written on every start from configuration: the demo user, whose password is public
// because it can only read, and the HR manager, whose password comes from HR_MANAGER_PASSWORD.
// Changing that variable and restarting changes the password; without it there is no HR manager.
@Component
class UserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final String demoPassword;
    private final String hrManagerPassword;

    UserSeeder(JdbcClient jdbc, PasswordEncoder passwords,
               @Value("${users.demo.password}") String demoPassword,
               @Value("${users.hr-manager.password:}") String hrManagerPassword) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.demoPassword = demoPassword;
        this.hrManagerPassword = hrManagerPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        save("demo", demoPassword, "VIEWER");
        if (hrManagerPassword.isBlank()) {
            log.warn("HR_MANAGER_PASSWORD is not set: nobody can change employees");
        } else {
            save("hr-manager", hrManagerPassword, "HR_MANAGER");
        }
    }

    // A new hash only when the password changed: BCrypt salts each hash, so hashing the same
    // password again would rewrite the row on every start for nothing.
    private void save(String username, String password, String role) {
        Optional<String> stored = jdbc.sql("SELECT password_hash FROM app_user WHERE username = :username")
                .param("username", username)
                .query(String.class)
                .optional();
        if (stored.isEmpty()) {
            jdbc.sql("INSERT INTO app_user (username, password_hash, role) VALUES (:username, :hash, :role)")
                    .param("username", username).param("hash", passwords.encode(password)).param("role", role)
                    .update();
        } else if (!passwords.matches(password, stored.get())) {
            jdbc.sql("UPDATE app_user SET password_hash = :hash, role = :role WHERE username = :username")
                    .param("username", username).param("hash", passwords.encode(password)).param("role", role)
                    .update();
        }
    }
}
