package com.ko2.payroll.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

// What the frontend needs to know about whoever is logged in: the name for the header, the role to
// hide what that user can't do. The server checks the role again on every request.
public record CurrentUser(String username, String role) {

    static CurrentUser of(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElse("");
        return new CurrentUser(authentication.getName(), role);
    }
}
