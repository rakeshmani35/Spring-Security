# Phase 6 — Spring Security JDBC Authentication with MySQL

## Goal

Replace the in-memory user store from Phase 3 with MySQL, retaining the custom form
login and session management from Phase 5 and USER/ADMIN access rules from Phase 4.

- Spring Boot 4.0.8, Java 21, Spring Security 7.x, Maven.
- MySQL 8.4 via Docker Compose. Only MySQL runs in Docker.
- JDBC (not JPA), HikariCP, BCrypt, Thymeleaf, Swagger UI, Postman.
- App runs locally in IntelliJ or through Maven, at port 8080.

## Architecture

Browser / Postman -> SecurityFilterChain -> AuthenticationManager
-> DaoAuthenticationProvider -> JdbcUserDetailsManager -> DataSource -> MySQL

DaoAuthenticationProvider uses PasswordEncoder.matches(raw, storedHash) to
verify passwords. Successful form login creates a security context retained in
the HTTP session; the browser sends the JSESSIONID cookie on later requests.

## Step 1 — Start only MySQL

From the project folder in Windows PowerShell or the IntelliJ terminal:

```powershell
docker compose up -d
docker compose ps
docker compose logs -f mysql
```

Wait for MySQL to be ready (health status healthy). Press Ctrl+C to leave the
log viewer without stopping MySQL. Host port 3308 avoids typical local 3306
and existing 3307 port conflicts.

Connection settings for IntelliJ Database tools / MySQL Workbench:

| Parameter | Value |
|---|---|
| Host | localhost |
| Port | 3308 |
| Database | security_db |
| Username | security_app |
| Password | securitypass |

These are local demo settings, not production credentials.

## Step 2 — Run the Spring Boot application locally

Open pom.xml as a Maven project in IntelliJ, use JDK 21, and run
SecurityJdbcApplication.main(). Alternatively:

```powershell
mvn spring-boot:run
```

Do not build an application Docker image. Spring Boot connects to the Docker
MySQL on localhost:3308, initializes schema.sql and seeds BCrypt-encoded
demo users if absent. No JPA entity or repository is required.

## Step 3 — Inspect the MySQL tables

```powershell
docker compose exec mysql mysql -u security_app -p security_db
```

Enter securitypass when prompted, then execute:

```sql
SHOW TABLES;
DESCRIBE users;
DESCRIBE authorities;
SELECT username, password, enabled FROM users;
SELECT username, authority FROM authorities ORDER BY username, authority;
SELECT u.username, u.enabled, a.authority
FROM users u JOIN authorities a ON u.username = a.username
ORDER BY u.username, a.authority;
```

Expected users:

| Username | Password for login | Enabled | Roles |
|---|---|---|---|
| user | User@123 | true | USER |
| admin | Admin@123 | true | USER, ADMIN |
| disabled | Disabled@123 | false | USER |

The password column contains a BCrypt hash, not the plaintext password.
Authorities store ROLE_USER and ROLE_ADMIN, since hasRole adds ROLE_.

## Step 4 — Browser form login

1. Open http://localhost:8080/dashboard; you are redirected to /login.
2. Enter user / User@123. The dashboard shows the logged-in identity.
3. Click User endpoint: HTTP 200.
4. Click Admin endpoint: HTTP 403.
5. Go back to dashboard and sign out. POST /logout includes a CSRF token.
6. Try admin / Admin@123: both protected role endpoints now work.
7. Try disabled / Disabled@123 and invalid password: login rejected.
8. Inspect DevTools > Application > Cookies for the JSESSIONID cookie.
   Server-side session storage is still the servlet container, not MySQL.

## Step 5 — Postman and Swagger UI

Set method GET, and use Authorization > Basic Auth with the above username
and password. Use a clean Postman session or clear cookies between users.
An existing authenticated session can affect results. For an unauthenticated
API test, set Accept: application/json and clear cookies and authorization.

| Endpoint | Authentication | Expected |
|---|---|---|
| /api/public | None | 200 |
| /api/me | Valid user | 200; identity and authorities |
| /api/user | user or admin | 200 |
| /api/admin | user | 403 |
| /api/admin | admin | 200 |
| /api/me | Invalid Basic credentials | 401 |
| /api/me | Disabled Basic account | 401 |

Swagger: http://localhost:8080/swagger-ui/index.html
Click Authorize and enter Basic Auth credentials. Clear previous authorization
and browser login cookies before switching users. Swagger only exposes GET APIs
for this learning exercise, so no CSRF token is required for these GET requests.
CSRF stays enabled for browser form login and logout.

## Step 6 — Prove that MySQL is the authentication source

Log out of the browser and clear Postman/Swagger cookies. Run in MySQL:

```sql
UPDATE users SET enabled = FALSE WHERE username = 'user';
```

Without restarting Spring Boot, attempt a fresh login as user. It should fail.
Restore and test again:

```sql
UPDATE users SET enabled = TRUE WHERE username = 'user';
```

Try a role change (log out and authenticate again):

```sql
INSERT INTO authorities (username, authority) VALUES ('user', 'ROLE_ADMIN');
-- fresh login as user; now /api/admin should succeed
DELETE FROM authorities WHERE username = 'user' AND authority = 'ROLE_ADMIN';
```

Existing authenticated sessions may hold the old authorities until a new login.

## Step 7 — Run integration tests

With MySQL running and the demo accounts in their original state:

```powershell
mvn test
```

The tests use the actual configured MySQL database (no H2 or mocked
UserDetailsService). They cover the stored hash, login, disabled users, roles,
HTTP Basic, public access, and CSRF. Tests assume the demo credentials and
roles above have not been modified. The application server need not be running.

## Step 8 — Persistence and cleanup

```powershell
docker compose down
docker compose up -d
```

The named volume retains data, including changes to users and roles.
To deliberately erase the learning database (destructive):

```powershell
docker compose down -v
```

Restarting MySQL with different environment variables does not reset users of
an already initialized MySQL volume.

## Production considerations

Disable demo seeding with DEMO_SEED=false, remove demo accounts from any
existing database, supply secrets via environment or secret managers, use
verified TLS, HTTPS and secure cookies, manage schema with versioned migrations,
and restrict DB privileges and Swagger access. Local HTTP Basic and the example
DB TLS settings are suitable only for a loopback learning environment.
JWT, OAuth2 and persisted HTTP sessions are deliberately excluded.

## Official docs

- https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/jdbc.html
- https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/dao-authentication-provider.html
- https://docs.spring.io/spring-boot/4.0/reference/testing/spring-boot-applications.html
