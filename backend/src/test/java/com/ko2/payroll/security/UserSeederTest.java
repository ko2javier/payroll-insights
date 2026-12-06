package com.ko2.payroll.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// The two users exist from the first start, and the database never holds a password, only its hash.
@SpringBootTest
class UserSeederTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private PasswordEncoder passwords;

    @Test
    void bothUsersExistWithTheirRoles() {
        // When
        Map<String, String> roles = jdbc.sql("SELECT username, role FROM app_user")
                .query((rs, row) -> Map.entry(rs.getString("username"), rs.getString("role")))
                .list().stream()
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        // Then
        assertThat(roles).containsExactlyInAnyOrderEntriesOf(Map.of("demo", "VIEWER", "hr-manager", "HR_MANAGER"));
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        // When
        String stored = jdbc.sql("SELECT password_hash FROM app_user WHERE username = 'hr-manager'")
                .query(String.class).single();

        // Then
        assertThat(stored).startsWith("$2").doesNotContain("hr-secret");
        assertThat(passwords.matches("hr-secret", stored)).isTrue();
    }
}
