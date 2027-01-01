package com.example.securityjpa;

import com.example.securityjpa.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SecurityIntegrationTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();

    @Test
    void publicAndProtectedEndpoints() throws Exception {
        assertThat(get("/api/public/hello", null, null).statusCode()).isEqualTo(200);
        assertThat(get("/api/me", null, null).statusCode()).isEqualTo(401);
        var response = get("/api/me", "user", "UserPass123!");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("ROLE_USER", "PROFILE_READ")
                .doesNotContain("password", "UserPass123!");
    }

    @Test
    void rejectedCredentials() throws Exception {
        assertThat(get("/api/me", "user", "wrong").statusCode()).isEqualTo(401);
        assertThat(get("/api/me", "missing", "wrong").statusCode()).isEqualTo(401);
        assertThat(get("/api/me", "disabled", "DisabledPass123!").statusCode()).isEqualTo(401);
        assertThat(get("/api/me", "locked", "LockedPass123!").statusCode()).isEqualTo(401);
    }

    @Test
    void rolesAndPermissions() throws Exception {
        assertThat(get("/api/user/profile", "user", "UserPass123!").statusCode()).isEqualTo(200);
        assertThat(get("/api/admin/dashboard", "user", "UserPass123!").statusCode()).isEqualTo(403);
        assertThat(get("/api/admin/dashboard", "admin", "AdminPass123!").statusCode()).isEqualTo(200);
        assertThat(get("/api/reports", "user", "UserPass123!").statusCode()).isEqualTo(403);
        assertThat(get("/api/reports", "manager", "ManagerPass123!").statusCode()).isEqualTo(200);
        assertThat(get("/api/admin/dashboard", "manager", "ManagerPass123!").statusCode()).isEqualTo(403);
        assertThat(get("/api/management", "manager", "ManagerPass123!").statusCode()).isEqualTo(403);
        assertThat(get("/api/management", "admin", "AdminPass123!").statusCode()).isEqualTo(200);
    }

    @Test
    void registrationRequiresCsrfAndStoresHashedPassword() throws Exception {
        String body = """
                {"username":"newuser","password":"NewUserPass123!"}
                """;
        assertThat(post(body, null).statusCode()).isEqualTo(403);
        var csrf = get("/api/public/csrf", null, null);
        assertThat(csrf.statusCode()).isEqualTo(200);
        var matcher = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(csrf.body());
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);
        assertThat(post("{\"username\":\"a\",\"password\":\"short\"}", token).statusCode()).isEqualTo(400);
        var created = post(body, token);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).contains("ROLE_USER").doesNotContain("ROLE_ADMIN", "NewUserPass123!");
        var stored = users.findByUsername("newuser").orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo("NewUserPass123!");
        assertThat(encoder.matches("NewUserPass123!", stored.getPasswordHash())).isTrue();
        assertThat(get("/api/me", "newuser", "NewUserPass123!").statusCode()).isEqualTo(200);
        assertThat(get("/api/admin/dashboard", "newuser", "NewUserPass123!").statusCode()).isEqualTo(403);

        // Obtain a fresh CSRF token before duplicate registration.
        var freshCsrf = get("/api/public/csrf", null, null);
        assertThat(freshCsrf.statusCode()).isEqualTo(200);
        var freshMatcher = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(freshCsrf.body());
        assertThat(freshMatcher.find()).isTrue();

        String freshToken = freshMatcher.group(1);
        assertThat(post(body, freshToken).statusCode()).isEqualTo(409);
    }

    @Test
    void swaggerAndOpenApiArePublic() throws Exception {
        assertThat(get("/swagger-ui/index.html", null, null).statusCode()).isEqualTo(200);
        assertThat(get("/v3/api-docs", null, null).statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> get(String path, String user, String password) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (user != null) {
            String value = Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
            request.header("Authorization", "Basic " + value);
        }
        return client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/public/register"))
                .header("Content-Type", "application/json");
        if (token != null) request.header("X-XSRF-TOKEN", token);
        return client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
