# Spring-Security-Default-Login

Phase 1 — Beginner: learn Spring Boot's default security without implementing a custom security configuration.

## Technology stack

- Java 17
- Spring Boot 4.0.8
- Spring Security (version managed by Spring Boot)
- Maven
- Spring MVC
- Springdoc OpenAPI 3.0.0
- Embedded Tomcat, port 8080
- No database, Docker, JWT or OAuth2 required in this phase

## Run using IntelliJ IDEA (Windows 11)

1. Extract the ZIP.
2. Select File → Open and select this project's pom.xml, or open the project directory.
3. Set the Project SDK to JDK 21 and reload Maven.
4. Run `com.example.security.SpringSecurityDefaultLoginApplication`.
5. Find the generated security password in the startup console. Username: `user`.
   The password changes on restart unless explicitly configured.

Alternatively, from PowerShell in the project root:

```powershell
java -version
mvn -version
mvn clean test
mvn spring-boot:run
```

## Browser: default form login

1. Open http://localhost:8080/api/hello
2. Spring Security redirects to http://localhost:8080/login.
3. Enter username `user` and the generated password.
4. Expected: `Welcome to Spring Security`.
5. Open http://localhost:8080/api/user to get `Logged-in user: user`.
6. In browser developer tools, inspect Application → Cookies → localhost for JSESSIONID.
7. Visit http://localhost:8080/logout and confirm logout. Verify the protected API requires login again.

The login form is provided by Spring Security, not a custom HTML page.

## Swagger UI

Open http://localhost:8080/swagger-ui/index.html and sign in if redirected.
Expand GET /api/hello or GET /api/user, then select Try it out → Execute.
Both GET operations are accessible through the authenticated browser session.
The OpenAPI document is at http://localhost:8080/v3/api-docs.

## Postman: HTTP Basic

Use a new request (remove session cookies from earlier requests).
Set method GET, URL http://localhost:8080/api/hello and header
`Accept: application/json`.

- Authorization → No Auth: expected 401 Unauthorized.
- Authorization → Basic Auth: enter username `user` and generated password.
  Expected 200 OK, body `Welcome to Spring Security`.
- Wrong password: expected 401 Unauthorized.

For /api/user with valid credentials, expected `Logged-in user: user`.

## Optional: fixed development credentials

After testing the default generated password, uncomment the nested
spring.security.user settings in application.yml, then restart the application.
Username becomes `admin`, password `admin123`, authority `ROLE_ADMIN`.
These credentials are strictly for local learning.

## What happens internally?

Spring Boot configures a SecurityFilterChain plus an in-memory UserDetailsService.
The default filter chain protects endpoints and selects form login or HTTP Basic
according to the request's content negotiation.

- Browser: request → redirect to login → authentication → HTTP session → controller.
- Postman: Authorization: Basic header → authentication → controller.
- JSESSIONID is an HTTP session identifier, not a JWT.
- 200 means success; 302 redirects; 401 means authentication is required or failed;
  403 can indicate authorization denial or CSRF rejection.

HTTP Basic uses Base64, not encryption; use HTTPS in real deployments.

## Automated tests

Run `mvn clean test`. The integration tests start a server on a random port and
verify the login page, redirect, authenticated and unauthenticated REST requests,
and OpenAPI document access. Tests use fixed test-only credentials independently
of the application's generated password.

## Scope

This learning project intentionally contains no SecurityConfig, PasswordEncoder,
custom UserDetailsService, database, JWT, or OAuth2. These will be introduced in
later phases.

Official references:
- https://docs.spring.io/spring-boot/4.0/reference/web/spring-security.html
- https://springdoc.org/
