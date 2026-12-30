# Phase 4 — Spring-Security-RBAC

Continue Phase 3 with **authorization**, using an in-memory report-management API.

## Stack
- Spring Boot 4.0.8 / Spring Security 7 (managed by Boot)
- Java 17 target; JDK 17 or 21, Maven 3.9+
- Spring MVC, springdoc 3.0.0, Swagger UI
- BCrypt, InMemoryUserDetailsManager, DaoAuthenticationProvider
- Optional Docker Compose; no database, JWT or OAuth2 yet.

## 1. Run locally (Windows / IntelliJ)

Open the project folder or pom.xml in IntelliJ IDEA. Set the project SDK to Java 17 or 21 and reload Maven.

```powershell
java -version
mvn -version
mvn clean test
mvn spring-boot:run
```

Alternatively, run `RbacApplication` or use Docker Desktop:

```powershell
docker compose up --build
# Stop and remove the container afterwards:
docker compose down
```

Open http://localhost:8080/swagger-ui/index.html or http://localhost:8080/dashboard.
The local application binds to loopback by default; the container publishes port 8080 only to host loopback.
Stop your Phase 3 application first if it is using the same port.

## 2. Roles and permissions

All accounts use the **local demo password `Demo@123`**.

| Username | Role authority | read | create | approve | delete |
|---|---|---|---|---|---|
| user | ROLE_USER | yes | no | no | no |
| auditor | ROLE_AUDITOR | yes | no | no | no |
| manager | ROLE_MANAGER | yes | yes | yes | no |
| admin | ROLE_ADMIN | yes | yes | yes | yes |

A role groups permissions. A permission describes an allowed action. Spring Security stores both as GrantedAuthority strings. Role names have the ROLE_ prefix by convention; permission names do not. Role.java explicitly maps roles to permissions; there is no automatic role inheritance. ADMIN does not automatically have ROLE_MANAGER. Its permissions and access to the management endpoint are explicitly granted.

## 3. Architecture and code study order

1. Permission.java: defines granular actions.
2. Role.java: converts each role and its permissions to GrantedAuthority objects.
3. SecurityConfig.java: configures users, BCrypt, DaoAuthenticationProvider, two filter chains, and method security. Only the first matching chain runs.
4. AccessController.java: returns the current principal and authorities.
5. ReportController.java: delegates to a different Spring-managed bean.
6. ReportService.java: protects business operations using @PreAuthorize.
7. RbacIntegrationTest.java: tests the real filter chain, authentication and method authorization.

HTTP API flow:

```text
Request -> FilterChainProxy -> API SecurityFilterChain (/api/**)
        -> CSRF check (for unsafe methods)
        -> BasicAuthenticationFilter
        -> AuthenticationManager / DaoAuthenticationProvider
        -> UserDetailsService + PasswordEncoder
        -> SecurityContext (principal + authorities)
        -> AuthorizationFilter (URL-level rules)
        -> DispatcherServlet -> ReportController
        -> Spring AOP method-security interceptor (@PreAuthorize)
        -> ReportService method (only if allowed)
```

Browser requests use the second security chain and UsernamePasswordAuthenticationFilter for form login. SecurityContext is request/thread-bound and may be restored from an existing browser session. The lab uses sessions for form login and CSRF tokens, not JWT.

Important APIs:
- `hasRole("ADMIN")` checks `ROLE_ADMIN`.
- `hasAuthority("ROLE_ADMIN")` checks the exact same string.
- `hasAuthority("report:approve")` checks that exact permission.
- `hasAnyRole("MANAGER", "ADMIN")` is an OR check.
- `@EnableMethodSecurity` enables method authorization; `@PreAuthorize` is evaluated before the method runs.
- Direct calls inside the same service (self-invocation) generally bypass the proxy. Use a separate Spring-managed bean for protected methods.

## 4. Endpoint access matrix

For write requests below, assume a valid CSRF token and request body and that the report ID exists.

| Method / Endpoint | Anonymous | user | auditor | manager | admin |
|---|---:|---:|---:|---:|---:|
| GET /api/public | 200 | 200 | 200 | 200 | 200 |
| GET /api/me | 401 | 200 | 200 | 200 | 200 |
| GET /api/admin | 401 | 403 | 403 | 403 | 200 |
| GET /api/management | 401 | 403 | 403 | 200 | 200 |
| GET /api/approval-access | 401 | 403 | 403 | 200 | 200 |
| GET /api/reports | 401 | 200 | 200 | 200 | 200 |
| POST /api/reports | — | 403 | 403 | 201 | 201 |
| POST /api/reports/1/approve | — | 403 | 403 | 200 | 200 |
| DELETE /api/reports/2 | — | 403 | 403 | 403 | 204 |

An unauthenticated write without a CSRF token may return 403 before authentication is attempted. Read endpoints are suitable for clearly observing 401 vs 403.

## 5. Browser testing

1. Open http://localhost:8080/dashboard.
2. Spring Security redirects to /login.
3. Enter user / Demo@123 and log in. The dashboard displays the user and GrantedAuthorities.
4. Visit http://localhost:8080/logout, then submit the generated logout confirmation.
5. Repeat using manager or admin.

## 6. Postman testing (recommended for authorization)

Import `postman/Spring-Security-RBAC.postman_collection.json`. Collection variables:
- baseUrl = http://localhost:8080
- username = user
- password = Demo@123
- csrfToken = (filled by Get CSRF Token)
- reportId = 1 (updated to the new ID on successful creation)

### A. Authentication
1. Send Public (no auth): 200.
2. Send No credentials (no auth): 401. Ensure Postman has no existing JSESSIONID/security context cookie.
3. Send Wrong password: 401.
4. Send Current user: 200. Inspect authorities.

### B. Role authorization
Set username to user. Send Admin only: 403.
Change username to admin and send Admin only: 200.
Change username to manager and send Management: 200, Admin only: 403.
AUDITOR has report:read but cannot access management.

### C. Permission authorization and CSRF
1. Set username to manager.
2. Send List reports: 200.
3. Send Get CSRF Token. The collection stores the token automatically in csrfToken.
4. Ensure Postman's cookie jar is enabled so JSESSIONID from the token response is reused.
5. Send Create report: 201, returning a new ID.
6. Send Approve report: 200 and status APPROVED.
7. Send Delete report: 403. Manager lacks report:delete.
8. Switch username to admin, clear the localhost cookie jar and fetch a new CSRF token.
9. Send Delete report: 204.
10. Switch back to user, clear the cookie jar and fetch a fresh token. Create and approve should return 403, while List returns 200.
11. Send Create without CSRF as admin: 403 even though the user has permission.

Manual write request example:
- Authorization -> Basic Auth -> manager / Demo@123
- GET /api/csrf -> copy token from JSON and keep the JSESSIONID cookie
- POST /api/reports -> Headers: X-CSRF-TOKEN: <copied token>, Content-Type: application/json
- Body (raw JSON): {"title":"Payment review"}
- Expected: 201 Created.

Clear cookies/re-fetch CSRF when changing identities. Always use the same host name (localhost vs 127.0.0.1) throughout the session. If a report was deleted, create another before retrying approve/delete.

## 7. Swagger testing

Open http://localhost:8080/swagger-ui/index.html.
1. Click Authorize, enter the username/password for a demo account, then test GET /api/me and GET /api/admin.
2. Use a fresh/incognito browser session for each identity if you have already logged into /dashboard. Log out of Swagger before changing Basic credentials.
3. For POST/DELETE, execute GET /api/csrf first and copy its token.
4. Paste it into the X-CSRF-TOKEN parameter on the write operation. Swagger sends same-origin cookies; the session must remain the same.
5. Inspect the HTTP status and response.

## 8. Debugging and exercises

Set `logging.level.org.springframework.security: DEBUG` in application.yml, restart, and set breakpoints in DaoAuthenticationProvider, AuthorizationFilter, and ReportService.
- Compare `hasRole("ADMIN")` to `hasAuthority("ROLE_ADMIN")`.
- Add REPORT_CREATE to the USER role, restart, and watch Create change from 403 to 201.
- Temporarily remove @PreAuthorize from create, observe the effect, then restore it. URL authentication alone is not action authorization.
- Add a new permission and protect a method.
- Try a mock user with ROLE_ADMIN only: the automated method-security test proves it does not automatically have report:read.
- Add @PostAuthorize for a read-only ownership check in a follow-up exercise; do not use it to prevent already-executed writes.

## 9. 401 vs 403

401: missing/invalid credentials on a protected API GET endpoint.
403: valid authentication without the necessary role/permission, or an invalid/missing CSRF token on a write.
201: created; 204: deleted with no response body; 404: missing report (for an authorized operation).

## 10. Scope / production notes
This is an intentionally local learning lab, not a production deployment. The demo password is hardcoded, shared, and only suitable for localhost. Use TLS, externalized credentials/identity, least-privilege permission assignments, appropriate audit logs, and secure session/cookie configuration in production. Do not expose the demo server publicly. Reports and users are stored in memory and reset on restart. Phase 5 can replace InMemoryUserDetailsManager with MySQL/JDBC while preserving the role and permission concepts.

References:
- https://docs.spring.io/spring-security/reference/7.0/servlet/authorization/authorize-http-requests.html
- https://docs.spring.io/spring-security/reference/7.0/servlet/authorization/method-security.html
- https://springdoc.org/
