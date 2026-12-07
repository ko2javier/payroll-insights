package com.ko2.payroll.security;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Login and logout are handled by Spring Security's own filters (SecurityConfig); this only answers
// "who am I". Without a session the request never gets here: it is a 401.
@RestController
@RequestMapping("/api/auth")
class AuthController {

    @GetMapping("/me")
    CurrentUser me(Authentication authentication) {
        return CurrentUser.of(authentication);
    }
}
