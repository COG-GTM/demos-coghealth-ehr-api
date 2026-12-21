package com.medchart.ehr.audit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;

/**
 * Single source of the acting user and client address for audit events,
 * shared by {@link AuditAspect} and services that call {@link PatientAccessLogger} directly.
 */
@Slf4j
public final class AuditRequestContext {

    public static final String SYSTEM_USER_ID = "system";
    public static final String SYSTEM_USER_NAME = "System User";
    public static final String ANONYMOUS_USER_ID = "anonymous";
    public static final String ANONYMOUS_USER_NAME = "Anonymous";

    private static final int MAX_IP_ADDRESS_LENGTH = 50;

    private AuditRequestContext() {
    }

    public static String currentUserId() {
        Authentication auth = authenticatedUser();
        if (auth != null) {
            return auth.getName();
        }
        return RequestContextHolder.getRequestAttributes() != null ? ANONYMOUS_USER_ID : SYSTEM_USER_ID;
    }

    public static String currentUserRole() {
        Authentication auth = authenticatedUser();
        if (auth == null) {
            return RequestContextHolder.getRequestAttributes() != null ? ANONYMOUS_USER_NAME : SYSTEM_USER_NAME;
        }
        if (auth.getAuthorities().isEmpty()) {
            return SYSTEM_USER_NAME;
        }
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.joining(","));
    }

    private static Authentication authenticatedUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return auth;
    }

    public static String clientIpAddress() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String xForwardedFor = request.getHeader("X-Forwarded-For");
                String ip = xForwardedFor != null && !xForwardedFor.isEmpty()
                        ? xForwardedFor.split(",")[0].trim()
                        : request.getRemoteAddr();
                return ip != null && ip.length() > MAX_IP_ADDRESS_LENGTH ? ip.substring(0, MAX_IP_ADDRESS_LENGTH) : ip;
            }
        } catch (Exception e) {
            log.debug("Could not get client IP", e);
        }
        return null;
    }
}
