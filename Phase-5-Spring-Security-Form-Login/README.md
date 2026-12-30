# Phase 5 — Custom login page and session management

Spring Boot 4.0.8 · Spring Security 7 (managed by Boot) · Java 21 · Maven · Thymeleaf · Swagger UI · Postman · Docker

This standalone lab continues Phase 4 RBAC, using two in-memory users. No database is required. The next learning phase can replace the in-memory user store with JDBC/MySQL.

## 1. Start the application

Open the project folder in IntelliJ, import pom.xml, choose JDK 21 and run FormLoginApplication.
From PowerShell in the project folder:

```powershell
mvn clean test
mvn spring-boot:run
```

Or with Docker Desktop:

```powershell
docker compose up --build
# To stop:
docker compose down
```

Open http://localhost:8080/dashboard. The browser redirects you to the custom login page.

Demo accounts:

| Username | Password | Roles |
|---|---|---|
| user | User@123 | USER |
| admin | Admin@123 | USER, ADMIN |

## 2. Read the code

- SecurityConfig: custom login and processing URL, password encoding, authorization, session policy, fixation protection, concurrent session policy, logout and session events.
- PageController: GET /login renders the Thymeleaf template; POST /login is processed by Spring Security, not an MVC controller.
- SessionController: APIs to inspect identity, session metadata and a sample session attribute.
- application.yml: session inactive timeout (5 minutes), cookie-only tracking, HttpOnly and SameSite=Lax.
- Templates: custom login, dashboard, admin UI. Thymeleaf th:action automatically inserts the CSRF hidden input into POST forms.

## 3. Browser testing (recommended first)

1. Visit /dashboard without logging in. Expect 302 to /login.
2. Enter a wrong password. Expect /login?error and an error message.
3. Open DevTools > Application > Cookies > http://localhost:8080. Note the JSESSIONID before login (CSRF token creates a session). Sign in with user. Compare the ID after login: it must change. Never share the ID.
4. Refresh /dashboard, visit /api/me and /api/session. Expect authenticated identity and session metadata without typing credentials again.
5. As user, visit /admin. Expect HTTP 403. Logout, then sign in as admin and try /admin again. Expect HTTP 200.
6. In a normal browser and a separate incognito/private window, sign in as user. Refresh the first session; expect /login?expired. The most recent session remains active.
7. Wait more than 5 minutes without sending any request to the application, then refresh /dashboard. Expect redirect to login (invalid session). The timeout is inactivity-based, not absolute.
8. Sign in again, click Sign out, and revisit /dashboard. Expect redirect to login. In DevTools Network, inspect the POST /logout request and its Set-Cookie response.

## 4. Postman testing

Use the same host (localhost, not 127.0.0.1) for every request. Keep Postman's cookie jar enabled and turn off automatic redirect following if you want to see original 302 responses.

Import the provided Postman collection. Run requests manually in order; the collection extracts CSRF tokens into its variables. A CSRF token is tied to the session and must be refreshed after successful login or logout.

Manual alternative:

1. GET http://localhost:8080/api/csrf. Copy the token in the JSON response; Postman stores JSESSIONID automatically.
2. POST http://localhost:8080/login. Body > x-www-form-urlencoded: username=user, password=User@123, _csrf=<token>. Expect 302 to /dashboard. The session ID changes.
3. GET http://localhost:8080/api/me -> 200. No Authorization header needed; cookie is used.
4. GET /api/csrf again, copy the new token.
5. POST /api/session/note with body note=hello and no CSRF token -> 403.
6. Repeat with body note=hello and _csrf=<new token> -> 200.
7. GET /api/session/note -> hello.
8. GET /api/admin/status -> 403 for user.
9. POST /logout with _csrf=<new token> -> 302 to /login?logout.
10. GET /api/me -> redirect to login (or invalid-session login URL if an old cookie remains).

## 5. Swagger UI

In the authenticated browser, open http://localhost:8080/swagger-ui.html. Try GET /api/me, GET /api/session, GET /api/admin/status. Swagger shares the browser cookie; do not use Basic or Bearer authorization. Use Postman for CSRF-protected POST requests (this lab does not automate Swagger CSRF headers).

## 6. Internal flow

GET /dashboard -> SecurityFilterChain -> anonymous -> redirect /login
GET /login -> PageController -> Thymeleaf + session-backed CSRF token
POST /login -> CsrfFilter -> UsernamePasswordAuthenticationFilter -> AuthenticationManager / ProviderManager -> DaoAuthenticationProvider -> UserDetailsService + BCryptPasswordEncoder
Success -> session authentication strategy rotates JSESSIONID -> SecurityContext saved in HTTP session -> redirect to saved request or /dashboard
Later request -> browser sends JSESSIONID -> servlet container retrieves session -> Spring Security restores SecurityContext -> authorization -> controller
POST /logout -> CsrfFilter -> LogoutFilter -> invalidates session and clears context/cookie -> redirect login

JSESSIONID is an opaque session identifier, not a JWT. It identifies server-side session state; credentials are not sent on each request. A session may exist before authentication due to request caching or CSRF token generation.

## 7. Production considerations

This lab deliberately uses local demo credentials and HTTP. For production, use HTTPS and Secure cookies, strong credential management, persistent users, rate limiting and monitoring. HttpSession and the default session registry are local to a single application instance; distributed deployment needs a deliberate shared-session and concurrent-session strategy, e.g. Spring Session with a supported shared store. Do not log session IDs or CSRF tokens. Keep CSRF enabled for session authentication.
