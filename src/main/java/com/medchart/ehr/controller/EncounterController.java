package com.medchart.ehr.controller;

import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.encounter.EncounterStatus;
import com.medchart.ehr.security.PatientAccessGuard;
import com.medchart.ehr.service.EncounterService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/v1/encounters")
public class EncounterController {

    private final EncounterService encounterService;
    private final PatientAccessGuard patientAccessGuard;

    public EncounterController(EncounterService encounterService, PatientAccessGuard patientAccessGuard) {
        this.encounterService = encounterService;
        this.patientAccessGuard = patientAccessGuard;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Encounter> getById(@PathVariable Long id) {
        return encounterService.findByIdWithDetails(id)
                .map(encounter -> {
                    patientAccessGuard.checkPatientAccess(encounter.getPatient().getId());
                    log.info("Provider {} accessed encounter {}",
                            patientAccessGuard.currentProviderId(), encounter.getEncounterNumber());
                    return ResponseEntity.ok(encounter);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/number/{encounterNumber}")
    public ResponseEntity<Encounter> getByNumber(@PathVariable String encounterNumber) {
        return encounterService.findByEncounterNumber(encounterNumber)
                .map(encounter -> {
                    patientAccessGuard.checkPatientAccess(encounter.getPatient().getId());
                    return ResponseEntity.ok(encounter);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/patient/{patientId}")
    public List<Encounter> getByPatient(@PathVariable Long patientId) {
        patientAccessGuard.checkPatientAccess(patientId);
        return encounterService.findByPatientId(patientId);
    }

    @GetMapping("/patient/{patientId}/paged")
    public Page<Encounter> getByPatientPaged(@PathVariable Long patientId, Pageable pageable) {
        patientAccessGuard.checkPatientAccess(patientId);
        return encounterService.findByPatientId(patientId, pageable);
    }

    @GetMapping("/provider/{providerId}")
    public List<Encounter> getByProvider(@PathVariable Long providerId) {
        patientAccessGuard.checkProviderScope(providerId);
        return encounterService.findByProviderId(providerId);
    }

    @GetMapping("/provider/{providerId}/schedule")
    public List<Encounter> getProviderSchedule(
            @PathVariable Long providerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        patientAccessGuard.checkProviderScope(providerId);
        return encounterService.getProviderSchedule(providerId, date);
    }

    @GetMapping("/date-range")
    public List<Encounter> getByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return onlyAttendedByCurrentProvider(encounterService.findByDateRange(startDate, endDate));
    }

    @GetMapping("/status/{status}")
    public List<Encounter> getByStatus(@PathVariable EncounterStatus status) {
        return onlyAttendedByCurrentProvider(encounterService.findByStatus(status));
    }

    @PostMapping
    public Encounter create(@RequestBody Encounter encounter) {
        patientAccessGuard.checkPatientAccess(encounter.getPatient() == null ? null : encounter.getPatient().getId());
        encounter.setId(null);
        encounter.setVersion(null);
        return encounterService.create(encounter);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Encounter> update(@PathVariable Long id, @RequestBody Encounter encounter) {
        return encounterService.findById(id)
                .map(existing -> {
                    patientAccessGuard.checkPatientAccess(existing.getPatient().getId());
                    if (encounter.getPatient() != null) {
                        patientAccessGuard.checkPatientAccess(encounter.getPatient().getId());
                    }
                    encounter.setId(id);
                    return ResponseEntity.ok(encounterService.update(encounter));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/check-in")
    public ResponseEntity<Void> checkIn(@PathVariable Long id) {
        encounterService.findById(id)
                .ifPresent(encounter -> patientAccessGuard.checkPatientAccess(encounter.getPatient().getId()));
        encounterService.checkIn(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<Void> start(@PathVariable Long id) {
        encounterService.findById(id)
                .ifPresent(encounter -> patientAccessGuard.checkPatientAccess(encounter.getPatient().getId()));
        encounterService.startEncounter(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<Void> complete(@PathVariable Long id, @RequestBody(required = false) String notes) {
        encounterService.findById(id)
                .ifPresent(encounter -> patientAccessGuard.checkPatientAccess(encounter.getPatient().getId()));
        encounterService.completeEncounter(id, notes);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable Long id) {
        encounterService.findById(id)
                .ifPresent(encounter -> patientAccessGuard.checkPatientAccess(encounter.getPatient().getId()));
        encounterService.cancelEncounter(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/no-show")
    public ResponseEntity<Void> noShow(@PathVariable Long id) {
        encounterService.findById(id)
                .ifPresent(encounter -> patientAccessGuard.checkPatientAccess(encounter.getPatient().getId()));
        encounterService.markNoShow(id);
        return ResponseEntity.ok().build();
    }

    private List<Encounter> onlyAttendedByCurrentProvider(List<Encounter> encounters) {
        if (patientAccessGuard.hasOrgWideAccess()) {
            return encounters;
        }
        Long providerId = patientAccessGuard.currentProviderId();
        return encounters.stream()
                .filter(e -> providerId != null && e.getAttendingProvider() != null
                        && providerId.equals(e.getAttendingProvider().getId()))
                .collect(Collectors.toList());
    }
}
