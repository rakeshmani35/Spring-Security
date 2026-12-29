# Phase 2 — Spring Security Internals

**Goal:** Understand the servlet request filter chain, authentication and authorization before writing our own user store or JWT authentication.

## Technology

- Spring Boot 4.0.8 / Spring Security 7.x (managed by Boot)
- Java 21, Maven, Spring MVC / embedded Tomcat
- Springdoc 3.0.0 / Swagger UI, Postman, Docker
- No database. The Boot auto-configured in-memory user is retained.

## 1. Run on Windows / IntelliJ

Stop the Phase 1 application if it occupies port 8080. Extract the ZIP, open pom.xml as a Maven project, choose JDK 21, reload Maven dependencies, and run SpringSecurityInternalsApplication.
Or run in PowerShell:

```powershell
mvn clean test
mvn spring-boot:run
```

Username: `user`. Look for **Using generated security password:** in the startup log.
The password changes on restart. A local-only alternative is setting the
`SPRING_SECURITY_USER_PASSWORD` environment variable before starting the app.
If testing role changes, restart after changing configuration.

## 2. Request pipeline

```mermaid
flowchart TD
    A[Browser or Postman] --> B[Servlet container]
    B --> C[DelegatingFilterProxy]
    C --> D[FilterChainProxy]
    D --> E[Matching SecurityFilterChain]
    E --> F[SecurityContextHolderFilter]
    F --> G[Selected security filters including CSRF]
    G --> H[Form login or HTTP Basic authentication filter]
    H --> I[AnonymousAuthenticationFilter if no authentication]
    I --> J[SecurityContextTraceFilter]
    J --> K[ExceptionTranslationFilter]
    K --> L[AuthorizationFilter]
    L --> M[DispatcherServlet]
    M --> N[Controller]
```

Simplified pipeline: the actual startup log lists every configured filter in actual order.
Filters may skip work for a request or terminate the chain. For example, POST /login
usually returns a redirect from its authentication filter, rather than a controller.
A SecurityFilterChain is a request matcher plus an ordered list of security filters.
FilterChainProxy selects the first matching chain. The container does not independently
register every Spring Security filter.

## 3. Authentication pipeline (username/password)

```mermaid
flowchart TD
    A[UsernamePasswordAuthenticationFilter or BasicAuthenticationFilter] --> B[Unauthenticated UsernamePasswordAuthenticationToken]
    B --> C[AuthenticationManager]
    C --> D[ProviderManager]
    D --> E[DaoAuthenticationProvider]
    E --> F[UserDetailsService]
    F --> G[InMemoryUserDetailsManager]
    E --> H[PasswordEncoder.matches]
    H --> I[Authenticated Authentication]
    I --> J[Calling filter stores Authentication in SecurityContext]
    J --> K[SecurityContextHolder]
```

AuthenticationManager is an interface; ProviderManager is the usual implementation.
DaoAuthenticationProvider calls UserDetailsService to load the user's stored details,
then compares the presented password with the stored password via PasswordEncoder.
The provider returns authenticated Authentication to the caller; the authentication
filter is responsible for updating the security context. Do not log credentials.
SecurityContextHolder normally uses a ThreadLocal strategy; SecurityContext contains
Authentication. Authentication carries principal, authorities, authentication state
and may carry credentials (usually erased after successful authentication).
It is not the same thing as a JWT. With the default browser form workflow, the
authenticated context is saved in the HTTP session and restored on later requests;
the thread-local context is cleared at the end of request processing.

## 4. Endpoints and expected results

| Method | Path | Authentication | Expected |
| --- | --- | --- | --- |
| GET | /api/public | None | 200 |
| GET | / | Browser, no login | 302 to /login |
| GET | /login | None | Default login form |
| GET | /api/secure | Correct Basic credentials | 200 |
| GET | /api/me | Correct Basic credentials | 200, principal and authorities |
| GET | /api/me | Wrong Basic credentials | 401 |
| GET | /api/admin | Correct USER credentials | 403 |
| POST | /api/secure | Correct Basic credentials, no CSRF token | 403 |
| GET | /logout | Logged-in browser | Confirmation page, then POST logout |
| GET | /swagger-ui/index.html | None | Swagger UI |

### Browser (form login)

1. Open http://localhost:8080/ in an incognito window.
2. Spring Security redirects to /login. Enter the generated password.
3. Open http://localhost:8080/api/me and inspect username, authentication type and roles.
4. In Developer Tools > Network, inspect the login redirect and session cookie (typically JSESSIONID). Do not share cookie values.
5. Refresh /api/me. Authentication is restored from the session; the password does not need to be checked again.
6. Go to http://localhost:8080/logout and confirm logout. Reopen / and verify a login prompt.

### Swagger (HTTP Basic)

Open http://localhost:8080/swagger-ui/index.html. Authorize with user and the startup password.
Try the public, secure, me and admin GET operations. POST without a CSRF token should fail.
The UI is intentionally public for the lab; the protected operations still require authentication.
A browser session may already authenticate requests. Use a new incognito session to isolate Basic tests.

### Postman

Import postman/Spring-Security-Internals.postman_collection.json.
Set the collection password variable locally to the startup password, then send requests.
Clear cookies for localhost (especially JSESSIONID) to isolate negative tests. Disable
automatic redirect following when inspecting browser-style 302 responses.

## 5. IntelliJ debugging exercise

Download Maven sources using the Maven tool window. Start the app in Debug mode.
Use Navigate > Class (Ctrl+N) to find these classes and set breakpoints in the indicated methods.
Use F8 (step over), F7 (step into), and F9 (resume).

| Class | Method | Observe |
| --- | --- | --- |
| FilterChainProxy | doFilterInternal | Matching security chain |
| SecurityContextHolderFilter | doFilter | Load context for the request |
| UsernamePasswordAuthenticationFilter | attemptAuthentication | Submitted form becomes a token |
| BasicAuthenticationFilter | doFilterInternal | Authorization header interpreted |
| ProviderManager | authenticate | Select provider supporting token |
| DaoAuthenticationProvider | retrieveUser | Load user details |
| InMemoryUserDetailsManager | loadUserByUsername | Default in-memory user lookup |
| DaoAuthenticationProvider | additionalAuthenticationChecks | PasswordEncoder comparison |
| AbstractAuthenticationProcessingFilter | successfulAuthentication | Form login success/context save |
| SecurityContextTraceFilter | doFilterInternal | Authentication before authorization |
| ExceptionTranslationFilter | doFilter | Map security exceptions into HTTP responses |
| AuthorizationFilter | doFilter | Decide whether access is permitted |
| SecurityController | currentUser | Inspect final Authentication safely |

Run separate flows: GET public endpoint, fresh browser form login, Postman Basic request
without stored cookies, bad password, and valid USER requesting admin.
Not every breakpoint is expected to trigger for each flow. In particular CSRF may
reject a POST before the authentication and authorization filters run. Avoid expanding
credential or session values in screenshots.

## 6. Key experiment: 401 vs 403 vs 302

- 401: Basic authentication failed (wrong password).
- 403: Valid ROLE_USER does not have ROLE_ADMIN; or a request fails CSRF checks.
- 302: Browser login redirect or successful form-login redirect.
- 200: Request allowed.

Try uncommenting or modifying access rules in SecurityConfig, restart, and repeat.
Do not disable CSRF as a shortcut. Changing the user's role to ADMIN in application.yml
can demonstrate the authorization decision; restore USER before running the test suite.

## 7. Docker (optional)

```powershell
docker compose up --build -d
docker compose logs -f
docker compose down
```

Get the generated password from the logs. No MySQL/container database is needed in this phase.

## 8. Completion checklist

- Explain DelegatingFilterProxy, FilterChainProxy and SecurityFilterChain.
- Explain how AuthenticationManager, ProviderManager, DaoAuthenticationProvider,
  UserDetailsService and PasswordEncoder work together.
- Inspect a successful Authentication in SecurityContextHolder, without returning credentials.
- Explain why form logins retain a session and why a Basic request can authenticate again.
- Explain authn vs authz, 401/403/302 and why CSRF stays enabled.
- Observe the actual filter ordering printed at startup.
- Run the tests with mvn clean test.

TRACE logging, the generated user, public Swagger, Basic over local HTTP, and
the diagnostic endpoint are intended for local learning only. Do not expose the app to
the internet. Use HTTPS for real deployments and appropriate production credential,
authorization, logging and CSRF/session settings.

## Further reading

- https://docs.spring.io/spring-security/reference/7.0/servlet/architecture.html
- https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/architecture.html
- https://docs.spring.io/spring-boot/4.0/reference/web/spring-security.html

Next phase: define a custom InMemoryUserDetailsManager, multiple users, roles and a BCrypt PasswordEncoder.
