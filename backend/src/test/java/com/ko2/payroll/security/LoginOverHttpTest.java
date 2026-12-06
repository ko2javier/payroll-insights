package com.ko2.payroll.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// The browser's way in, over real HTTP: MockMvc doesn't write the servlet container's cookie
// attributes, and these are what keep the session out of reach of scripts and other sites.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LoginOverHttpTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Test
    void theLoginPageGetsACsrfTokenAndTheLoginAHardenedSessionCookie() throws Exception {
        // Given: on opening, the app asks who is logged in; nobody is, but the answer brings the CSRF cookie
        HttpResponse<String> me = http.send(request("/api/auth/me").GET().build(), HttpResponse.BodyHandlers.ofString());
        String csrfToken = cookieValue(me, "XSRF-TOKEN");

        // When: the login form sends the token back in a header, as Angular does
        HttpResponse<String> login = http.send(request("/api/auth/login")
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("Cookie", "XSRF-TOKEN=" + csrfToken)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString("username=demo&password=demo"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(me.statusCode()).isEqualTo(401);
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(setCookie(login, "JSESSIONID"))
                .contains("HttpOnly")
                .contains("Secure")
                .containsIgnoringCase("SameSite=Strict");
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static String setCookie(HttpResponse<?> response, String name) {
        List<String> cookies = response.headers().allValues("Set-Cookie");
        return cookies.stream().filter(cookie -> cookie.startsWith(name + "=")).findFirst()
                .orElseThrow(() -> new AssertionError("no " + name + " cookie in " + cookies));
    }

    private static String cookieValue(HttpResponse<?> response, String name) {
        String cookie = setCookie(response, name);
        return cookie.substring(name.length() + 1, cookie.indexOf(';'));
    }
}
