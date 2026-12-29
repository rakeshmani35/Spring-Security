package com.example.securityinternals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.security.user.password=local-test-password")
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    @Autowired MockMvc mvc;

    @Test
    void publicEndpoint() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test
    void browserIsRedirected() throws Exception {
        mvc.perform(get("/").accept(MediaType.TEXT_HTML))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void correctBasicCredentials() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("user", "local-test-password")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("user"))
            .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));
    }

    @Test
    void wrongPassword() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("user", "wrong")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void userCannotAccessAdmin() throws Exception {
        mvc.perform(get("/api/admin").with(httpBasic("user", "local-test-password")))
            .andExpect(status().isForbidden());
    }

    @Test
    void csrfStillEnabled() throws Exception {
        mvc.perform(post("/api/secure").with(httpBasic("user", "local-test-password")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/secure").with(httpBasic("user", "local-test-password")).with(csrf()))
            .andExpect(status().isOk());
    }

    @Test
    void loginFormAuthenticates() throws Exception {
        mvc.perform(formLogin().user("user").password("local-test-password"))
            .andExpect(status().is3xxRedirection());
    }
}
