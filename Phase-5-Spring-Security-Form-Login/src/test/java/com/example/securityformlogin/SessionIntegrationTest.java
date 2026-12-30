package com.example.securityformlogin;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SessionIntegrationTest {

    @LocalServerPort int port;

    private class Browser {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER).build();

        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> post(String path, String body) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        }

        String csrf() throws Exception {
            var response = get("/api/csrf");
            assertEquals(200, response.statusCode());
            var matcher = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(response.body());
            assertTrue(matcher.find(), response.body());
            return encode(matcher.group(1));
        }

        String sessionId() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> cookie.getName().equals("JSESSIONID"))
                    .findFirst().orElseThrow().getValue();
        }

        HttpResponse<String> login(String username, String password) throws Exception {
            return post("/login", "username=" + encode(username) + "&password="
                    + encode(password) + "&_csrf=" + csrf());
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void redirect(HttpResponse<String> response, String suffix) {
        assertEquals(302, response.statusCode());
        assertTrue(response.headers().firstValue("Location").orElse("").endsWith(suffix),
                response.headers().toString());
    }

    @Test
    void customLoginAndAnonymousRedirect() throws Exception {
        Browser browser = new Browser();
        redirect(browser.get("/dashboard"), "/login");
        var page = browser.get("/login");
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Sign in"));
        assertTrue(page.body().contains("name=\"_csrf\""));
    }

    @Test
    void invalidCredentialsRejected() throws Exception {
        redirect(new Browser().login("user", "wrong"), "/login?error");
    }

    @Test
    void successfulLoginRotatesSessionIdAndPersistsIdentity() throws Exception {
        Browser browser = new Browser();
        browser.csrf();
        String before = browser.sessionId();
        redirect(browser.login("user", "User@123"), "/dashboard");
        assertNotEquals(before, browser.sessionId());
        var me = browser.get("/api/me");
        assertEquals(200, me.statusCode());
        assertTrue(me.body().contains("ROLE_USER"));
        assertEquals(200, browser.get("/dashboard").statusCode());
        assertTrue(browser.get("/api/session").body().contains("300"));
    }

    @Test
    void authorizationRestrictsAdmin() throws Exception {
        Browser user = new Browser();
        redirect(user.login("user", "User@123"), "/dashboard");
        assertEquals(403, user.get("/api/admin/status").statusCode());
        Browser admin = new Browser();
        redirect(admin.login("admin", "Admin@123"), "/dashboard");
        assertEquals(200, admin.get("/admin").statusCode());
        assertEquals(200, admin.get("/api/admin/status").statusCode());
    }

    @Test
    void csrfRequiredAndSessionAttributePersists() throws Exception {
        Browser user = new Browser();
        redirect(user.login("user", "User@123"), "/dashboard");
        user.csrf(); // Authentication rotates the CSRF token; establish the new token first.
        assertEquals(403, user.post("/api/session/note", "note=hello").statusCode());
        assertEquals(200, user.post("/api/session/note", "note=hello&_csrf=" + user.csrf()).statusCode());
        assertTrue(user.get("/api/session/note").body().contains("hello"));
    }

    @Test
    void logoutRequiresCsrfAndInvalidatesSession() throws Exception {
        Browser browser = new Browser();
        redirect(browser.login("user", "User@123"), "/dashboard");
        browser.csrf(); // Establish a fresh token after authentication.
        assertEquals(403, browser.post("/logout", "").statusCode());
        redirect(browser.post("/logout", "_csrf=" + browser.csrf()), "/login?logout");
        redirect(browser.get("/dashboard"), "/login");
    }

    @Test
    void secondLoginExpiresFirstSession() throws Exception {
        Browser first = new Browser();
        Browser second = new Browser();
        redirect(first.login("user", "User@123"), "/dashboard");
        redirect(second.login("user", "User@123"), "/dashboard");
        redirect(first.get("/dashboard"), "/login?expired");
        assertEquals(200, second.get("/dashboard").statusCode());
    }

    @Test
    void swaggerAvailableAfterLogin() throws Exception {
        Browser admin = new Browser();
        redirect(admin.login("admin", "Admin@123"), "/dashboard");
        assertEquals(200, admin.get("/v3/api-docs").statusCode());
        assertEquals(200, admin.get("/swagger-ui/index.html").statusCode());
    }
}
