package com.medchart.ehr.config;

import com.medchart.ehr.controller.AuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = {
    "medchart.security.oidc.issuer=",
    "medchart.security.oidc.client-id="
})
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void currentUserReadsIdentityFromValidatedOidcToken() throws Exception {
        mockMvc.perform(get("/auth/me").with(jwt().jwt(token -> token
                .subject("oidc-subject-1")
                .claim("preferred_username", "dr.test")
                .claim("email", "dr.test@example.test"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subject").value("oidc-subject-1"))
            .andExpect(jsonPath("$.username").value("dr.test"));
    }

    @Test
    void currentUserRequiresBearerToken() throws Exception {
        mockMvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me/")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsBearerTokenWhenOidcIsNotConfigured() throws Exception {
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer legacy-hs512-token"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void legacyPasswordLoginIsGone() throws Exception {
        for (String prefix : new String[] {"/auth", "/api/auth"}) {
            mockMvc.perform(post(prefix + "/login").with(jwt())).andExpect(status().isNotFound());
            mockMvc.perform(post(prefix + "/register").with(jwt())).andExpect(status().isNotFound());
        }
    }
}
