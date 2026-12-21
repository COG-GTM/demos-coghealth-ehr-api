package com.medchart.ehr.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuditRequestContextTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void fallsBackToSystemUserWhenUnauthenticated() {
        assertEquals("system", AuditRequestContext.currentUserId());
        assertEquals("System User", AuditRequestContext.currentUserRole());
    }

    @Test
    void ignoresAnonymousAuthentication() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertEquals("system", AuditRequestContext.currentUserId());
        assertEquals("System User", AuditRequestContext.currentUserRole());
    }

    @Test
    void usesAuthenticatedUserAndRoles() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "dr.test", null, AuthorityUtils.createAuthorityList("ROLE_PHYSICIAN")));

        assertEquals("dr.test", AuditRequestContext.currentUserId());
        assertEquals("ROLE_PHYSICIAN", AuditRequestContext.currentUserRole());
    }
}
