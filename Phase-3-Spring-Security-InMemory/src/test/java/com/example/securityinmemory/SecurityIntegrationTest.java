package com.example.securityinmemory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserDetailsService users;
    @Autowired PasswordEncoder encoder;

    @Test void publicIsOpen() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test void apiWithoutCredentialsIs401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test void wrongPasswordIs401() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("user", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test void lockedUserIs401() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("locked", "locked123")))
                .andExpect(status().isUnauthorized());
    }

    @Test void userIdentityAndRole() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("user", "user123")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.authorities").isArray());
        mvc.perform(get("/api/user/profile").with(httpBasic("user", "user123")))
                .andExpect(status().isOk());
    }

    @Test void userCannotAccessAdmin() throws Exception {
        mvc.perform(get("/api/admin/dashboard").with(httpBasic("user", "user123")))
                .andExpect(status().isForbidden());
    }

    @Test void managerHasTwoRolesButNotAdmin() throws Exception {
        mvc.perform(get("/api/user/profile").with(httpBasic("manager", "manager123")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/manager/dashboard").with(httpBasic("manager", "manager123")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/dashboard").with(httpBasic("manager", "manager123")))
                .andExpect(status().isForbidden());
    }

    @Test void adminHasAllThreeRoles() throws Exception {
        for (String path : new String[]{"/api/user/profile", "/api/manager/dashboard", "/api/admin/dashboard"}) {
            mvc.perform(get(path).with(httpBasic("admin", "admin123"))).andExpect(status().isOk());
        }
    }

    @Test void serviceMethodChecksPermission() throws Exception {
        mvc.perform(get("/api/reports").with(httpBasic("user", "user123")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reports").with(httpBasic("manager", "manager123")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/reports/write-permission").with(httpBasic("manager", "manager123")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/write-permission").with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk());
    }

    @Test void postNeedsCsrfAndPermission() throws Exception {
        mvc.perform(post("/api/reports").with(httpBasic("admin", "admin123")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/reports").with(httpBasic("admin", "admin123")).with(csrf()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/reports").with(httpBasic("manager", "manager123")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test void browserRedirectsToLogin() throws Exception {
        mvc.perform(get("/dashboard").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/login")));
    }

    @Test void realFormLoginSessionAndLogout() throws Exception {
        var result = mvc.perform(formLogin().user("user").password("user123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard")).andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get("/api/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user"));
        mvc.perform(post("/logout").accept(MediaType.TEXT_HTML).session(session).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test void storedPasswordIsHashed() {
        String hash = users.loadUserByUsername("user").getPassword();
        assertThat(hash).isNotEqualTo("user123");
        assertThat(encoder.matches("user123", hash)).isTrue();
        assertThat(encoder.matches("wrong", hash)).isFalse();
    }

    @Test void openApiDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"));
    }
}
