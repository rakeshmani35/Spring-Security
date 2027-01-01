# Phase 7 — Spring-Security-JPA-MySQL

Build custom database-backed authentication with Spring Security 7, Spring Data JPA and MySQL. Run the Java application locally (IntelliJ or Maven); only MySQL runs in Docker.

## Stack

- Java 17 target (works with Java 17 or 21), Maven, Spring Boot 4.0.8
- Spring Security, Spring MVC, Spring Data JPA, Hibernate, BCrypt
- MySQL 8.4, Docker Compose, Swagger/OpenAPI 3.0.0, Postman
- JUnit integration tests: H2 in test scope only (no Docker needed to run tests)

## 1. Start MySQL

Open PowerShell in this project directory, start Docker Desktop, then:

```powershell
docker compose up -d
docker compose ps
docker compose logs -f mysql
```

Wait until the MySQL container becomes healthy. Press Ctrl+C to stop following logs, not the container.

| Configuration | Value |
|---|---|
| Host | localhost |
| Host port | 3307 (container port 3306) |
| Database | security_jpa_db |
| Application database user | security_app |
| Application database password | security_app_dev |
| Root password | root_dev_password |

Port 3307 is intentionally chosen to avoid conflicts with existing MySQL on 3306. If 3307 is in use, set `$env:MYSQL_PORT="3308"` **in the same PowerShell session** before both Docker Compose and Maven. If launching in IntelliJ, set the same environment variables in its Run Configuration. To customize the MySQL passwords, set MYSQL_PASSWORD and MYSQL_ROOT_PASSWORD prior to the first Docker start; MySQL initialization variables do not change users in a previously initialized volume.

## 2. Run the Java application locally

```powershell
mvn clean test
mvn spring-boot:run
```

Or open pom.xml as a Maven project in IntelliJ, select JDK 17/21 and run SecurityJpaApplication.

- Application: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html
- OpenAPI: http://localhost:8080/v3/api-docs

If port 8080 is occupied, set SERVER_PORT in the application environment and update the Postman baseUrl. There is no Dockerfile for the Java app.

## 3. Observe the database

Hibernate creates the custom tables at application startup. DemoDataInitializer seeds the roles and the following users with BCrypt-encoded passwords (only inserts missing rows).

| Username | Password | Roles | Status |
|---|---|---|---|
| user | UserPass123! | USER | Enabled |
| manager | ManagerPass123! | USER, MANAGER | Enabled |
| admin | AdminPass123! | USER, ADMIN | Enabled |
| disabled | DisabledPass123! | USER | Disabled |
| locked | LockedPass123! | USER | Locked |

Role permissions: USER = PROFILE_READ; MANAGER = PROFILE_READ, REPORT_READ; ADMIN = PROFILE_READ, REPORT_READ, USER_MANAGE.

```powershell
docker compose exec mysql mysql -u security_app -p security_jpa_db
```

Enter security_app_dev, then run:

```sql
SHOW TABLES;
SELECT id, username, enabled, locked, LEFT(password_hash, 7) AS hash_prefix FROM app_users;
SELECT * FROM app_roles;
SELECT * FROM user_roles;
SELECT * FROM role_permissions;

SELECT u.username, r.name AS role_name, p.permission
FROM app_users u
JOIN user_roles ur ON ur.user_id = u.id
JOIN app_roles r ON r.id = ur.role_id
JOIN role_permissions p ON p.role_id = r.id
ORDER BY u.username, r.name, p.permission;
```

Expected application tables:
- app_users: ID, username, password_hash, enabled, locked.
- app_roles: ID and unique role name (without ROLE_ prefix).
- user_roles: many-to-many association between users and roles.
- role_permissions: collection of permission strings assigned to each role.

These tables belong to our JPA model, not Spring Security. No default users/authorities JDBC schema, JWT tables, or database session store is configured.

## 4. Internal authentication flow

```text
Postman / Swagger -- HTTP Basic username + password -->
BasicAuthenticationFilter
    -> AuthenticationManager (ProviderManager)
        -> DaoAuthenticationProvider
            -> CustomUserDetailsService.loadUserByUsername(...)
                -> UserRepository.findByUsername(...)
                    -> Hibernate -> MySQL
                <- AppUser + roles + permissions
            <- CustomUserDetails (security snapshot)
            -> account enabled / lock checks
            -> BCryptPasswordEncoder.matches(rawPassword, hash)
    <- authenticated Authentication (credentials erased)
    -> SecurityContextHolder
    -> URL/method authorization
    -> REST controller
```

- UserDetails defines the information Spring Security needs about an account.
- UserDetailsService loads the account and throws UsernameNotFoundException if missing. It does not validate the password.
- DaoAuthenticationProvider performs account checks and password verification.
- CustomUserDetails maps role names to ROLE_USER, ROLE_ADMIN, etc., combines permissions, and uses a separate snapshot (not the JPA entity). It implements CredentialsContainer so the provider manager can erase the password hash after authentication.
- @EntityGraph fetches the roles and role permissions needed for this lookup. The mapping happens inside a read-only transaction; open-in-view is disabled.
- hasRole("ADMIN") checks ROLE_ADMIN; hasAuthority("REPORT_READ") checks the exact permission.
- In Spring Security 7 an authenticated password factor authority (FACTOR_PASSWORD) may also appear in /api/me. It is generated by Spring Security, not stored in the role tables.

Phase 6 JdbcUserDetailsManager performed SQL against a JDBC schema. Here a custom UserDetailsService calls the JPA repository and maps the resulting entity into CustomUserDetails. The provider and password encoder remain core authentication components.

## 5. Test with Postman (recommended)

Import the included .postman_collection.json and run in numerical order. It contains its own collection variables and expected-status assertions. No environment import is required. Keep the cookie jar enabled; use the same hostname throughout.

| Order | Request | Expected |
|---|---|---|
| 01 | GET /api/public/hello (No Auth) | 200 |
| 02 | GET /api/me (No Auth) | 401 |
| 03 | GET /api/me (user) | 200 |
| 04 | GET /api/me (wrong password) | 401 |
| 05 | GET /api/me (unknown user) | 401 |
| 06 | GET /api/me (disabled) | 401 |
| 07 | GET /api/me (locked) | 401 |
| 08 | GET /api/user/profile (user) | 200 |
| 09 | GET /api/admin/dashboard (user) | 403 |
| 10 | GET /api/admin/dashboard (admin) | 200 |
| 11 | GET /api/reports (user) | 403 |
| 12 | GET /api/reports (manager) | 200 |
| 13 | GET /api/admin/dashboard (manager) | 403 |
| 14 | GET /api/management (manager) | 403 |
| 15 | GET /api/management (admin) | 200 |
| 16 | POST /api/public/register without CSRF | 403 |
| 17 | GET /api/public/csrf | 200; saves CSRF token |
| 18 | POST /api/public/register invalid input | 400 |
| 19 | POST /api/public/register valid input | 201; generates unique username |
| 20 | GET /api/me (registered user) | 200 |
| 21 | GET /api/admin/dashboard (registered user) | 403 |
| 22 | POST /api/public/register same username | 409 |
| 23 | GET /v3/api-docs | 200 |

For steps 17–22, Postman retains the XSRF-TOKEN cookie from the GET request and sends the returned token in X-XSRF-TOKEN for POST requests. The collection saves the masked token returned by the server; do not substitute the raw cookie for the header. Step 19 generates a new username each run, and steps 20–22 reuse it.

Public registration accepts only username and password, creates a USER, and never accepts a role assignment. Use a username of 3–64 lowercase characters starting with a letter; passwords must be 12–64 printable non-space ASCII characters for this lab. The response never includes a password/hash.

401 = not authenticated (missing/invalid credentials or account not permitted to authenticate).
403 = authenticated but lacking role/permission, or rejected by CSRF protection.
201 = created; 400 = invalid request; 409 = duplicate username.

## 6. Swagger

Open http://localhost:8080/swagger-ui.html, click Authorize, and enter one of the demo accounts using the basicAuth scheme. Try /api/me, /api/user/profile, /api/admin/dashboard, /api/reports. Change the account via Authorize to compare permissions.

Use Postman for the registration/CSRF sequence; Swagger is primarily provided for read endpoints in this lab.

## 7. Experiment with custom account status

While the app runs, update a demo account in MySQL:

```sql
UPDATE app_users SET locked = TRUE WHERE username = 'user';
-- Repeat Postman request 03: now 401.
UPDATE app_users SET locked = FALSE WHERE username = 'user';
-- Repeat: 200 again.
```

Because authentication is stateless and HTTP Basic is verified for each protected request, the new database status applies to the next request. No authentication session is stored. The CSRF cookie is not an authentication cookie.

## 8. Tests and shutdown

```powershell
mvn clean test
docker compose down
```

Tests use a separate H2 in-memory database and real HTTP calls to a random local port; they do not validate MySQL-specific behavior. The Postman sequence validates the actual local MySQL-backed app.

docker compose down retains the named MySQL volume. To intentionally reset **all data in this project's database volume**, run docker compose down -v and then docker compose up -d. Do not run the reset if you need your existing data.

## Lab vs production

This project is local-only HTTP Basic, with demo passwords, Swagger public, a persistent test database and Hibernate ddl-auto=update. For production use HTTPS, external secrets, no demo users, migration tooling, monitoring and login abuse protection, appropriate registration controls, stronger password policy, and a reviewed authorization/session or token architecture. To stop seeding new demo accounts set DEMO_SEED_ENABLED=false before startup; this does not delete existing demo accounts. Account and credential expiration are intentionally fixed to true (not expired) in this phase.

References:
- https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/user-details-service.html
- https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/dao-authentication-provider.html
- https://springdoc.org/
