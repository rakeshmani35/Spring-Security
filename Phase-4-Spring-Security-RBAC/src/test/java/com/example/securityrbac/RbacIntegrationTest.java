package com.example.securityrbac;

import com.example.securityrbac.service.ReportService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RbacIntegrationTest {

    private static final String PASSWORD = "Demo@123";

    @Autowired MockMvc mvc;
    @Autowired ReportService reports;

    @Test
    void publicEndpointIsAnonymous() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test
    void missingCredentialsReturns401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void incorrectPasswordReturns401() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("admin", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void browserRedirectsToLogin() throws Exception {
        mvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void browserFormLoginWorks() throws Exception {
        mvc.perform(formLogin().user("user").password(PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void authenticatedIdentityContainsRoleAndPermission()
            throws Exception {

        mvc.perform(get("/api/me")
                        .with(httpBasic("manager", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("manager"))
                .andExpect(jsonPath("$.authorities").isArray())
                .andExpect(jsonPath("$.authorities").value(
                        hasItems(
                                "FACTOR_PASSWORD",
                                "ROLE_MANAGER",
                                "report:approve",
                                "report:create",
                                "report:read"
                        )
                ));
    }

    @ParameterizedTest
    @CsvSource({"user,403,403,403", "auditor,403,403,403", "manager,403,200,200", "admin,200,200,200"})
    void urlAuthorization(String username, int admin, int management, int approval) throws Exception {
        mvc.perform(get("/api/admin").with(httpBasic(username, PASSWORD))).andExpect(status().is(admin));
        mvc.perform(get("/api/management").with(httpBasic(username, PASSWORD))).andExpect(status().is(management));
        mvc.perform(get("/api/approval-access").with(httpBasic(username, PASSWORD))).andExpect(status().is(approval));
    }

    @ParameterizedTest
    @CsvSource({"user,403,403", "auditor,403,403", "manager,201,200", "admin,201,200"})
    void methodAuthorization(String username, int create, int approve) throws Exception {
        mvc.perform(get("/api/reports").with(httpBasic(username, PASSWORD))).andExpect(status().isOk());
        mvc.perform(post("/api/reports").with(httpBasic(username, PASSWORD)).with(csrf())
                        .contentType("application/json").content("{\"title\":\"Test report\"}"))
                .andExpect(status().is(create));
        mvc.perform(post("/api/reports/1/approve").with(httpBasic(username, PASSWORD)).with(csrf()))
                .andExpect(status().is(approve));
    }

    @ParameterizedTest
    @CsvSource({"user", "auditor", "manager"})
    void nonAdminCannotDelete(String username) throws Exception {
        mvc.perform(delete("/api/reports/2").with(httpBasic(username, PASSWORD)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanDelete() throws Exception {
        mvc.perform(delete("/api/reports/2").with(httpBasic("admin", PASSWORD)).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void writeWithoutCsrfDeniedEvenForAdmin() throws Exception {
        mvc.perform(post("/api/reports").with(httpBasic("admin", PASSWORD))
                        .contentType("application/json").content("{\"title\":\"CSRF test\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void realCsrfTokenAndSessionCanBeUsedByPostman() throws Exception {
        var result = mvc.perform(get("/api/csrf").with(httpBasic("manager", PASSWORD)))
                .andExpect(status().isOk()).andReturn();
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.token");
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        mvc.perform(post("/api/reports").session(session).with(httpBasic("manager", PASSWORD))
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json").content("{\"title\":\"Real CSRF test\"}"))
                .andExpect(status().isCreated());
    }

    // Verifies method-level authorization independently of the HTTP filter chain.
    @Test
    @WithMockUser(roles = "ADMIN")
    void adminRoleAloneDoesNotImplyReadPermission() {
        assertThrows(AccessDeniedException.class, reports::list);
    }

    @Test
    @WithMockUser(authorities = "report:create")
    void createPermissionWorksWithoutAdminRole() {
        reports.create("Permission-only test");
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"));
    }
}
