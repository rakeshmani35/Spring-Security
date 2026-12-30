# Phase 3 — Spring Security InMemory

A standalone learning project following **Phase 2 — Spring Security internal architecture**.

## Stack
- Spring Boot 4.0.8, Spring Security 7 (managed by Boot), Java 21, Maven
- Spring MVC, Springdoc OpenAPI 3.0.0 / Swagger UI
- Browser form login, HTTP Basic, role and permission checks
- No database, JDBC, JWT or OAuth2 in this phase

## 1. Run on Windows 11 / IntelliJ

Open the root directory containing pom.xml as a Maven project. Set Project SDK and
Maven runner to JDK 21. Let Maven import dependencies.
Run SpringSecurityInMemoryApplication, or use PowerShell:

    mvn clean test
    mvn spring-boot:run

Optional Docker (Docker Desktop running):

    docker build -t spring-security-inmemory .
    docker run --rm -p 8080:8080 --name spring-security-inmemory spring-security-inmemory

If port 8080 is occupied, stop the previous learning project or run with
`--server.port=8081` and adjust URLs. Docker can use `-p 8081:8080`.

## 2. Demo users

| Username | Password | Roles | Extra authorities |
|---|---|---|---|
| user | user123 | USER | none |
| manager | manager123 | USER, MANAGER | report:read |
| admin | admin123 | USER, MANAGER, ADMIN | report:read, report:write |
| locked | locked123 | USER | account locked; cannot authenticate |

These are deliberately simple local training credentials. Do not deploy publicly.
Use HTTPS for HTTP Basic outside localhost. Remove demo accounts and DEBUG security
logging before production use. No raw passwords are stored in UserDetails; the
demo passwords are specified in Java only to make the learning lab repeatable.

## 3. Browser tests

1. Open http://localhost:8080/ (public).
2. Click Protected dashboard. Spring Security redirects to its generated /login page.
3. First enter user / wrong to see the login failure; then user / user123.
4. Open My identity and authorities. The authenticated user appears.
5. User API returns 200; Manager API and Admin API return 403.
6. Click Logout (confirmation), confirm the generated form, then visit dashboard again.
   You should be redirected to login. Repeat using manager and admin.
7. Try locked / locked123. Authentication fails even with the correct password.

Use a private browser window or clear cookies if previous login state is confusing.
The form login uses a server-side HTTP session; the browser stores the JSESSIONID
cookie, not the password. Spring Security's form logout requires a CSRF token.

## 4. Swagger tests

URL: http://localhost:8080/swagger-ui/index.html

Use GET /api/public without authentication. Click Authorize, enter a demo account
using the basicAuth scheme, then test GET /api/me. Change credentials via the
Authorize dialog. Test the endpoint matrix below. To avoid an existing form-login
session taking precedence, use a separate private browser window.

POST /api/reports remains CSRF-protected. Swagger HTTP Basic alone will not supply
the required CSRF token, so a 403 is expected. The read-only GET
/api/reports/write-permission demonstrates the same service permission without a write.
Neither endpoint persists any data; this is a permission demonstration.

## 5. Postman tests

Import postman/Phase3.postman_collection.json.
The variable baseUrl defaults to http://localhost:8080. All requests include
the intended Basic credentials or explicitly use no authentication. Clear localhost
cookies from Postman if you have been testing form login. Do not follow redirects
automatically when diagnosing 302 responses.

| GET endpoint | no auth | user | manager | admin |
|---|---:|---:|---:|---:|
| /api/public | 200 | 200 | 200 | 200 |
| /api/me | 401 | 200 | 200 | 200 |
| /api/user/profile | 401 | 200 | 200 | 200 |
| /api/manager/dashboard | 401 | 403 | 200 | 200 |
| /api/admin/dashboard | 401 | 403 | 403 | 200 |
| /api/reports | 401 | 403 | 200 | 200 |
| /api/reports/write-permission | 401 | 403 | 403 | 200 |

Wrong password and locked account: 401 for Basic authentication.
Missing CSRF on POST /api/reports: 403 even with admin credentials.
MockMvc tests cover successful POST with CSRF.

## 6. Internal architecture recap

Form login:
Browser -> DelegatingFilterProxy -> FilterChainProxy -> SecurityFilterChain
-> UsernamePasswordAuthenticationFilter -> AuthenticationManager (ProviderManager)
-> DaoAuthenticationProvider -> UserDetailsService (InMemoryUserDetailsManager)
-> PasswordEncoder.matches(raw, BCrypt hash) -> authenticated Authentication
-> SecurityContextHolder + SecurityContextRepository (session for form login)
-> AuthorizationFilter -> Controller -> method security (when annotated).

Basic authentication:
Client sends Authorization: Basic base64(username:password) on a request.
BasicAuthenticationFilter calls the same provider, user service and password encoder.
Then the authenticated context reaches authorization. Basic is not encryption,
nor JWT; use TLS. This example has a shared chain and does not force statelessness.

Breakpoints in IntelliJ:
1. SecurityConfig.userDetailsService (startup)
2. org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.attemptAuthentication
3. org.springframework.security.web.authentication.www.BasicAuthenticationFilter.doFilterInternal
4. org.springframework.security.authentication.ProviderManager.authenticate
5. org.springframework.security.authentication.dao.DaoAuthenticationProvider.retrieveUser
6. org.springframework.security.provisioning.InMemoryUserDetailsManager.loadUserByUsername
7. org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder.matches
8. org.springframework.security.web.access.intercept.AuthorizationFilter.doFilter
9. ReportService.readReport or writeReport

## 7. Learn the classes

- SecurityConfig: Bean registration, endpoint rules, authentication provider, explicit
  API 401 entry point, form login, HTTP Basic, logout, method security.
- UserDetails: username, password hash, account flags, authorities.
- UserDetailsService: contract for looking up a user by username.
- InMemoryUserDetailsManager: stores users in JVM memory (no database table).
- BCryptPasswordEncoder: hashes raw passwords with a salt; matches compares raw password
  to stored hash. Same raw password can produce different hashes.
- DaoAuthenticationProvider: loads user details, validates password and account state.
  The startup warning about skipping automatic UserDetailsService registration is
  expected here: the explicit provider receives the UserDetailsService directly.
- hasRole("ADMIN"): checks ROLE_ADMIN (Spring adds the ROLE_ prefix).
- hasAuthority("report:read"): checks that exact granted authority.
- ReportService: method security with @PreAuthorize.
- Roles are not implicitly hierarchical. Manager/admin have multiple authorities
  explicitly assigned to them. Spring Security may add authentication-factor
  authorities in addition to the configured roles/permissions.
- Session data and in-memory users disappear when the process restarts. No table is
  created. Phase 4 can replace the in-memory store with MySQL/JdbcUserDetailsManager.

## 8. Exercises
- Add an AUDITOR account with report:read but no report:write.
- Add a disabled account with .disabled(true) and test its login.
- Add a role-protected endpoint and a test for 200 / 403 / 401.
- Inspect stored hashes using a debugger (never expose hashes over an endpoint).
- Compare the same user's authentication with form login and Basic authentication.

## 9. References
- https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/in-memory.html
- https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html
- https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html
- https://springdoc.org/
