package com.example.securityjdbc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class JdbcSecurityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcUserDetailsManager users;
    @Autowired PasswordEncoder encoder;

    @Test void loadsRealMysqlUserAndBcryptHash() {
        var user = users.loadUserByUsername("user");
        assertThat(user.getPassword()).startsWith("$2");
        assertThat(encoder.matches("User@123", user.getPassword())).isTrue();
    }

    @Test void publicApiWorks() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test void browserRedirectsToLogin() throws Exception {
        mvc.perform(get("/dashboard").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/login")));
    }

    @Test void formLoginWorks() throws Exception {
        mvc.perform(formLogin().user("user").password("User@123"))
                .andExpect(authenticated().withUsername("user"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test void wrongPasswordFails() throws Exception {
        mvc.perform(formLogin().user("user").password("wrong"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test void disabledAccountFails() throws Exception {
        mvc.perform(formLogin().user("disabled").password("Disabled@123"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test void userCanAccessUserEndpoint() throws Exception {
        mvc.perform(get("/api/user").with(httpBasic("user", "User@123")))
                .andExpect(status().isOk());
    }

    @Test void userCannotAccessAdminEndpoint() throws Exception {
        mvc.perform(get("/api/admin").with(httpBasic("user", "User@123")))
                .andExpect(status().isForbidden());
    }

    @Test void adminCanAccessAdminEndpoint() throws Exception {
        mvc.perform(get("/api/admin").with(httpBasic("admin", "Admin@123")))
                .andExpect(status().isOk());
    }

    @Test void badBasicCredentialsReturn401() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("user", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test void loginWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/login").param("username", "user").param("password", "User@123"))
                .andExpect(status().isForbidden());
    }
}
