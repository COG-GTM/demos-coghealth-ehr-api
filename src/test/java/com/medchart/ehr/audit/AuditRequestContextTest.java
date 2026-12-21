package com.medchart.ehr.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuditRequestContextTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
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
    void attributesUnauthenticatedHttpRequestsToAnonymous() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertEquals("anonymous", AuditRequestContext.currentUserId());
        assertEquals("Anonymous", AuditRequestContext.currentUserRole());
    }

    @Test
    void usesAuthenticatedUserAndRoles() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "dr.test", null, AuthorityUtils.createAuthorityList("ROLE_PHYSICIAN")));

        assertEquals("dr.test", AuditRequestContext.currentUserId());
        assertEquals("ROLE_PHYSICIAN", AuditRequestContext.currentUserRole());
    }

    @Test
    void capsForwardedAddressToAuditColumnLength() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "x".repeat(80) + ", 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertEquals("x".repeat(50), AuditRequestContext.clientIpAddress());
    }

    @Test
    void usesFirstForwardedAddress() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertEquals("203.0.113.7", AuditRequestContext.clientIpAddress());
    }
}
