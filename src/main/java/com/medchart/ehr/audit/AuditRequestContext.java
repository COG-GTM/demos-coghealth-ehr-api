package com.medchart.ehr.audit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * Single source of the acting user and client address for audit events,
 * shared by {@link AuditAspect} and services that call {@link PatientAccessLogger} directly.
 */
@Slf4j
public final class AuditRequestContext {

    public static final String CURRENT_USER_ID = "system";
    public static final String CURRENT_USER_NAME = "System User";

    private AuditRequestContext() {
    }

    public static String clientIpAddress() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String xForwardedFor = request.getHeader("X-Forwarded-For");
                if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
                    return xForwardedFor.split(",")[0].trim();
                }
                return request.getRemoteAddr();
            }
        } catch (Exception e) {
            log.debug("Could not get client IP", e);
        }
        return null;
    }
}
