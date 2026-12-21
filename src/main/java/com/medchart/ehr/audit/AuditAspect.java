package com.medchart.ehr.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Optional;

@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditService auditService;

    @Around("@annotation(com.medchart.ehr.audit.AuditAccess)")
    public Object auditAccess(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        AuditAccess auditAccess = method.getAnnotation(AuditAccess.class);

        PatientIdSource patientIdSource = auditAccess.patientIdSource();
        Long patientId = null;
        if (patientIdSource == PatientIdSource.FIRST_LONG_ARGUMENT) {
            patientId = extractPatientId(joinPoint.getArgs());
        } else if (patientIdSource == PatientIdSource.RESULT) {
            patientId = extractPatientIdFromArguments(joinPoint.getArgs());
        }
        String userId = getCurrentUserId();

        AuditEvent.AuditEventBuilder eventBuilder = AuditEvent.builder()
                .userId(userId)
                .userName(getCurrentUserName())
                .patientId(patientId)
                .action(auditAccess.action())
                .resourceType(auditAccess.resourceType())
                .description(auditAccess.description())
                .ipAddress(AuditRequestContext.clientIpAddress())
                .userAgent(AuditRequestContext.userAgent());

        try {
            Object result = joinPoint.proceed();
            if (patientIdSource == PatientIdSource.RESULT) {
                Long resultPatientId = extractPatientIdFromResult(result);
                eventBuilder.patientId(resultPatientId != null ? resultPatientId : patientId);
            }
            eventBuilder.success(true);
            auditService.saveAuditEventAsync(eventBuilder.build());
            return result;
        } catch (Exception e) {
            eventBuilder.success(false);
            eventBuilder.errorMessage(e.getMessage());
            auditService.saveAuditEventAsync(eventBuilder.build());
            throw e;
        }
    }

    private Long extractPatientId(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof Long) {
                return (Long) arg;
            }
        }
        return null;
    }

    private Long extractPatientIdFromArguments(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof PatientScoped) {
                return extractPatientIdFromResult(arg);
            }
        }
        return null;
    }

    private Long extractPatientIdFromResult(Object result) {
        Object value = result instanceof Optional ? ((Optional<?>) result).orElse(null) : result;
        if (!(value instanceof PatientScoped)) {
            return null;
        }
        try {
            return ((PatientScoped) value).auditPatientId();
        } catch (RuntimeException e) {
            log.debug("Could not resolve patient id from audited result", e);
            return null;
        }
    }

    private String getCurrentUserId() {
        return "system";
    }

    private String getCurrentUserName() {
        return "System User";
    }
}
