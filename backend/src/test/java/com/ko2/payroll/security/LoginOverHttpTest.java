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

    @Test
    void loggingInGivesANewSessionIdSoAPlantedOneIsWorthNothing() throws Exception {
        // Given: an attacker logs in as demo and gets the victim's browser to use that session
        String planted = sessionId(login("demo", "demo", null));

        // When: the victim, with the planted session, logs in as the HR manager
        HttpResponse<String> victim = login("hr-manager", "hr-secret", planted);

        // Then: the HR manager's session is a new one, unknown to the attacker
        assertThat(victim.statusCode()).isEqualTo(200);
        assertThat(sessionId(victim)).isNotEqualTo(planted);
    }

    @Test
    void behindTheHttpsProxyTheCsrfCookieIsSecureToo() throws Exception {
        // When: the request comes through nginx, which ends HTTPS and says so in X-Forwarded-Proto
        HttpResponse<String> me = http.send(request("/api/auth/me").header("X-Forwarded-Proto", "https").GET().build(),
                HttpResponse.BodyHandlers.ofString());

        // Then: the server knows it was HTTPS, so the token's cookie is only ever sent over HTTPS
        assertThat(setCookie(me, "XSRF-TOKEN")).contains("Secure");
    }

    @Test
    void anAnonymousVisitorGetsNoSession() throws Exception {
        // When
        HttpResponse<String> me = http.send(request("/api/auth/me").GET().build(), HttpResponse.BodyHandlers.ofString());

        // Then: no server memory spent on visitors who haven't logged in
        assertThat(me.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("JSESSIONID="));
    }

    // Logs in as the browser would: first a CSRF token, from the session if there is one, then the form
    private HttpResponse<String> login(String username, String password, String sessionId) throws Exception {
        HttpRequest.Builder me = request("/api/auth/me").GET();
        if (sessionId != null) {
            me.header("Cookie", "JSESSIONID=" + sessionId);
        }
        String csrfToken = cookieValue(http.send(me.build(), HttpResponse.BodyHandlers.ofString()), "XSRF-TOKEN");
        String cookies = "XSRF-TOKEN=" + csrfToken + (sessionId != null ? "; JSESSIONID=" + sessionId : "");
        return http.send(request("/api/auth/login")
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("Cookie", cookies)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString("username=" + username + "&password=" + password))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String sessionId(HttpResponse<?> response) {
        return cookieValue(response, "JSESSIONID");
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
