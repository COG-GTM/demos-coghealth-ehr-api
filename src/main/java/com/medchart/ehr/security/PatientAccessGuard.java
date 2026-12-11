package com.medchart.ehr.security;

import com.medchart.ehr.domain.auth.User;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Record-level access to patient data. ADMIN and STAFF work across the organization; a PROVIDER only
 * sees patients they have a care relationship with (primary provider, or provider on one of the
 * patient's encounters). A user with no linked provider sees no patients.
 */
@Component
@RequiredArgsConstructor
public class PatientAccessGuard {

    private final PatientRepository patientRepository;

    public boolean hasOrgWideAccess() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_STAFF"));
    }

    public Long currentProviderId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User) {
            return ((User) auth.getPrincipal()).getProviderId();
        }
        return null;
    }

    public void checkPatientAccess(Long patientId) {
        if (hasOrgWideAccess()) {
            return;
        }
        Long providerId = currentProviderId();
        if (patientId == null || providerId == null
                || patientRepository.countCareRelationships(patientId, providerId) == 0) {
            throw new AccessDeniedException("Access to patient record denied");
        }
    }

    public void checkPatientAccessByMrn(String mrn) {
        if (hasOrgWideAccess()) {
            return;
        }
        checkPatientAccess(patientRepository.findByMrn(mrn).map(Patient::getId).orElse(null));
    }

    public void checkProviderScope(Long providerId) {
        if (hasOrgWideAccess()) {
            return;
        }
        Long ownProviderId = currentProviderId();
        if (ownProviderId == null || !ownProviderId.equals(providerId)) {
            throw new AccessDeniedException("Access to provider records denied");
        }
    }
}
