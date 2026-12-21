package com.medchart.ehr.audit;

import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.encounter.EncounterStatus;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.legacy.EncounterExportService;
import com.medchart.ehr.repository.EncounterRepository;
import com.medchart.ehr.service.EncounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.test.util.ReflectionTestUtils;

import javax.persistence.EntityManager;
import javax.persistence.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EncounterAuditTest {

    private static final Long ENCOUNTER_ID = 5L;
    private static final Long PATIENT_ID = 11L;

    private EncounterRepository repository;
    private AuditService auditService;
    private EncounterService service;
    private Encounter encounter;

    @BeforeEach
    void setUp() {
        repository = mock(EncounterRepository.class);
        auditService = mock(AuditService.class);
        service = proxied(new EncounterService(repository));

        encounter = new Encounter();
        encounter.setId(ENCOUNTER_ID);
        encounter.setEncounterNumber("ENC-TEST-5");
        encounter.setStatus(EncounterStatus.SCHEDULED);
        encounter.setNotes("Clinical note text");
        encounter.setPatient(Patient.builder().id(PATIENT_ID).build());
        when(repository.findById(ENCOUNTER_ID)).thenReturn(Optional.of(encounter));
        when(repository.findByIdWithDetails(ENCOUNTER_ID)).thenReturn(Optional.of(encounter));
        when(repository.save(any(Encounter.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private <T> T proxied(T target) {
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAspect(new AuditAspect(auditService));
        return factory.getProxy();
    }

    private List<AuditEvent> auditEvents(int expected) {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService, times(expected)).saveAuditEventAsync(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void stateTransitionsRecordPatientIdNotEncounterId() {
        service.checkIn(ENCOUNTER_ID);
        service.startEncounter(ENCOUNTER_ID);
        service.completeEncounter(ENCOUNTER_ID, "Follow up in 3 months");
        service.cancelEncounter(ENCOUNTER_ID);
        service.markNoShow(ENCOUNTER_ID);

        List<AuditEvent> events = auditEvents(5);
        assertEquals(List.of("Check in patient for encounter", "Start encounter", "Complete encounter",
                        "Cancel encounter", "Mark encounter no-show"),
                events.stream().map(AuditEvent::getDescription).collect(Collectors.toList()));
        for (AuditEvent event : events) {
            assertEquals(AuditAction.UPDATE, event.getAction());
            assertEquals("Encounter", event.getResourceType());
            assertEquals(PATIENT_ID, event.getPatientId());
            assertTrue(event.getSuccess());
            assertFalse(event.getDescription().contains("Follow up"));
        }
    }

    @Test
    void encounterReadByIdRecordsPatientId() {
        service.findByIdForProvider(ENCOUNTER_ID, 9L);

        AuditEvent event = auditEvents(1).get(0);
        assertEquals(AuditAction.READ, event.getAction());
        assertEquals("View encounter for provider", event.getDescription());
        assertEquals(PATIENT_ID, event.getPatientId());
    }

    @Test
    void patientEncounterListRecordsPatientIdArgument() {
        service.findByPatientId(PATIENT_ID);

        AuditEvent event = auditEvents(1).get(0);
        assertEquals(AuditAction.READ, event.getAction());
        assertEquals(PATIENT_ID, event.getPatientId());
    }

    @Test
    void multiPatientSearchDoesNotRecordProviderIdAsPatient() {
        service.getProviderSchedule(9L, LocalDate.of(2026, 1, 15));

        AuditEvent event = auditEvents(1).get(0);
        assertEquals(AuditAction.SEARCH, event.getAction());
        assertNull(event.getPatientId());
    }

    @Test
    void createRecordsPatientOfSavedEncounter() {
        Encounter created = new Encounter();
        created.setPatient(Patient.builder().id(PATIENT_ID).build());

        service.create(created);

        AuditEvent event = auditEvents(1).get(0);
        assertEquals(AuditAction.CREATE, event.getAction());
        assertEquals(PATIENT_ID, event.getPatientId());
    }

    @Test
    void transitionOnMissingEncounterRecordsNoPatient() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        service.checkIn(99L);

        AuditEvent event = auditEvents(1).get(0);
        assertNull(event.getPatientId());
        assertTrue(event.getSuccess());
    }

    @Test
    void failedTransitionIsAuditedAsFailure() {
        when(repository.save(any(Encounter.class))).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, () -> service.completeEncounter(ENCOUNTER_ID, null));

        AuditEvent event = auditEvents(1).get(0);
        assertFalse(event.getSuccess());
        assertEquals("Complete encounter", event.getDescription());
    }

    @Test
    void patientHistoryExportIsAuditedAsExportForPatient() {
        Query patientQuery = mock(Query.class);
        when(patientQuery.getSingleResult()).thenReturn(new Object[] {"MRN-TEST-1", "Ana", "Sample", null, "1980-02-03"});
        Query encounterQuery = mock(Query.class);
        when(encounterQuery.getResultList()).thenReturn(List.of());
        EntityManager entityManager = mock(EntityManager.class);
        when(entityManager.createNativeQuery(contains("FROM patients"))).thenReturn(patientQuery);
        when(entityManager.createNativeQuery(contains("FROM encounters"))).thenReturn(encounterQuery);
        EncounterExportService exportService = new EncounterExportService();
        ReflectionTestUtils.setField(exportService, "entityManager", entityManager);
        ReflectionTestUtils.setField(exportService, "patientAccessLogger", mock(PatientAccessLogger.class));
        EncounterExportService audited = proxied(exportService);

        audited.exportPatientEncounterHistory(PATIENT_ID);

        AuditEvent event = auditEvents(1).get(0);
        assertEquals(AuditAction.EXPORT, event.getAction());
        assertEquals("Encounter", event.getResourceType());
        assertEquals(PATIENT_ID, event.getPatientId());
    }

    @Test
    void failedCreateStillRecordsPatientFromArgument() {
        when(repository.save(any(Encounter.class))).thenThrow(new IllegalStateException("db down"));
        Encounter created = new Encounter();
        created.setPatient(Patient.builder().id(PATIENT_ID).build());

        assertThrows(IllegalStateException.class, () -> service.create(created));

        AuditEvent event = auditEvents(1).get(0);
        assertFalse(event.getSuccess());
        assertEquals(PATIENT_ID, event.getPatientId());
    }
}
