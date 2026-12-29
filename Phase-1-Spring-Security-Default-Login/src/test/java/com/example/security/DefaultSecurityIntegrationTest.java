package com.example.security;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.security.user.name=testuser",
                "spring.security.user.password=testpass"
        }
)
class DefaultSecurityIntegrationTest {

    @LocalServerPort
    private int port;

    // No cookies and no automatic redirects, making each request independent.
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Test
    void unauthenticatedBrowserRequestRedirectsToLogin() throws Exception {
        var response = get("/api/hello", "text/html", null);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("location").orElseThrow())
                .endsWith("/login");
    }

    @Test
    void generatedLoginPageIsAvailable() throws Exception {
        var response = get("/login", "text/html", null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("username", "password");
    }

    @Test
    void unauthenticatedApiRequestReturns401() throws Exception {
        assertThat(get("/api/hello", "application/json", null).statusCode())
                .isEqualTo(401);
    }

    @Test
    void invalidBasicCredentialsReturn401() throws Exception {
        assertThat(get("/api/hello", "application/json", "testuser:wrong").statusCode())
                .isEqualTo(401);
    }

    @Test
    void validBasicCredentialsAllowApiAccess() throws Exception {
        var response = get("/api/hello", "application/json", "testuser:testpass");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("Welcome to Spring Security");
    }

    @Test
    void userEndpointShowsAuthenticatedUsername() throws Exception {
        var response = get("/api/user", "application/json", "testuser:testpass");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("Logged-in user: testuser");
    }

    @Test
    void openApiDocumentationRequiresAuthentication() throws Exception {
        assertThat(get("/v3/api-docs", "application/json", null).statusCode())
                .isEqualTo(401);
        var response = get("/v3/api-docs", "application/json", "testuser:testpass");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("/api/hello", "/api/user");
    }

    private HttpResponse<String> get(String path, String accept, String credentials)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", accept)
                .GET();

        if (credentials != null) {
            var encoded = Base64.getEncoder()
                    .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + encoded);
        }

        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
