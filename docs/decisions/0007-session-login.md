# 0007 — Login with a server session, not a JWT

**Date:** 2026-12-07
**Status:** accepted
**Replaces:** basic authentication on the reverse proxy, and "Login and roles" in *Out of scope*

## Context

Two kinds of user: the **HR manager**, who changes salaries, and a **read-only demo** account that
anyone may use to look around. The browser is the only client, and nginx serves the app and the API
from the same origin.

## Options

| Option | Why not, or why |
|---|---|
| JWT kept by the app (`localStorage`) | Any script on the page can read it, so one XSS bug hands out the session. Logging out or revoking a user means a blocklist anyway |
| JWT in an HttpOnly cookie | Safe from scripts, but then it is a cookie and needs CSRF protection like a session, plus expiry and revocation done by hand |
| OIDC with an identity server (Keycloak) | The right answer for single sign-on across several apps. For one app it is another container and about half a gigabyte of memory |
| **Server session in an HttpOnly cookie** | **What the IETF draft *OAuth 2.0 for Browser-Based Apps* and OWASP recommend for a browser app on one origin: no token within reach of JavaScript. Spring Security does it out of the box** |

JWTs fit a different problem: services calling services, or clients that are not browsers. That is
where the other KO2 projects use them.

## Decision

- **Users** in `app_user` (`V4`), with **BCrypt** hashes. `UserSeeder` writes them on every start:
  `demo` / `demo` (`VIEWER`), and `hr-manager`, whose password comes from `HR_MANAGER_PASSWORD`.
  Without that variable there is no HR manager. Changing it and restarting changes the password.
- **Login:** Spring Security's form login on `POST /api/auth/login`, answering JSON instead of a
  redirect. `GET /api/auth/me` says who is logged in; `POST /api/auth/logout` ends the session.
- **The cookie:** `HttpOnly` (no script can read it), `Secure` (HTTPS only), `SameSite=Strict` (no
  other site's page sends it), 30 minutes idle. The id lives only in the cookie, never in a URL.
- **CSRF** stays on, in the mode for single-page apps: the token goes in a cookie the page can read,
  and Angular's `HttpClient` sends it back in a header. A page on another site cannot read it, so it
  cannot forge the header.
- **Session fixation:** the session id changes at login, so an id planted before it is worth nothing.
- **No session for anonymous requests:** the request cache is off, so a 401 does not open one.
- **Roles:** reading needs any user; every change needs `HR_MANAGER`. It is checked twice: by URL, so
  a viewer is refused before the request body is read and learns nothing from validation errors;
  and with `@PreAuthorize` on the controller, next to the code it protects.
- **One origin, no CORS.** In development `ng serve` proxies `/api/` to the backend, as nginx does in
  production; `CorsConfig` is gone.
- The frontend only hides what a viewer cannot do. The server refuses it anyway.

## How it is tested

- MockMvc: 401 without a session, 403 for a viewer's changes (before validation too), 403 without
  the CSRF token, `/me`, logout, the login's JSON answer.
- Over real HTTP (`LoginOverHttpTest`): the cookie attributes the servlet container writes, the
  CSRF round trip as Angular does it, a new session id at login when an attacker has planted one,
  and no session for an anonymous visitor. MockMvc's mock session does not show the id change the
  container makes, so this one is tested against the real server.
- In the browser: logging in again right after logging out, without a reload, was refused. Logging
  out clears the CSRF cookie and nothing had asked for a new one; the app now asks "who am I" after
  logging out, which brings it.

## Consequences

- Sessions live in the backend's memory: **a restart logs everyone out**. With one instance and one
  HR manager that is acceptable. More instances would need Spring Session on Redis or PostgreSQL.
- A login attempt costs a BCrypt hash, by design. There is no rate limit on the login yet; on the
  server, nginx can add one (`limit_req`).
- Moving to OIDC later only changes how the user logs in. The roles and `@PreAuthorize` stay.
