package com.medchart.ehr.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MedicationAuditLoggerTest {

    @Mock
    private AuditEventRepository auditEventRepository;

    @InjectMocks
    private MedicationAuditLogger logger;

    private AuditEvent savedEvent() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditEventRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void prescriptionCreatedForControlledSubstanceIncludesSchedule() {
        logger.logPrescriptionCreated(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "Oxycodone", true, "II", "10.0.0.1");

        AuditEvent event = savedEvent();
        assertEquals("7", event.getUserId());
        assertEquals("PHYSICIAN", event.getUserName());
        assertEquals(11L, event.getPatientId());
        assertEquals("MRN-TEST-1", event.getPatientMrn());
        assertEquals(AuditAction.CREATE, event.getAction());
        assertEquals("MedicationOrder", event.getResourceType());
        assertEquals(99L, event.getResourceId());
        assertEquals("Prescribed Oxycodone (Schedule II) for patient MRN-TEST-1", event.getDescription());
        assertEquals("10.0.0.1", event.getIpAddress());
        assertNotNull(event.getTimestamp());
        assertTrue(event.getSuccess());
    }

    @Test
    void prescriptionCreatedForNonControlledOmitsSchedule() {
        logger.logPrescriptionCreated(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "Metformin", false, null, "10.0.0.1");

        assertEquals("Prescribed Metformin for patient MRN-TEST-1", savedEvent().getDescription());
    }

    @Test
    void prescriptionModifiedRecordsChange() {
        logger.logPrescriptionModified(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "Metformin", "dose", "500mg", "1000mg", "10.0.0.2");

        AuditEvent event = savedEvent();
        assertEquals(AuditAction.UPDATE, event.getAction());
        assertEquals("Modified Metformin for patient MRN-TEST-1: dose changed from '500mg' to '1000mg'",
                event.getDescription());
        assertEquals(99L, event.getResourceId());
        assertTrue(event.getSuccess());
    }

    @Test
    void prescriptionCancelledRecordsReason() {
        logger.logPrescriptionCancelled(7L, "NURSE", 11L, "MRN-TEST-1", 99L,
                "Lisinopril", "Adverse reaction", "10.0.0.3");

        AuditEvent event = savedEvent();
        assertEquals(AuditAction.DELETE, event.getAction());
        assertEquals("NURSE", event.getUserName());
        assertEquals("Cancelled Lisinopril for patient MRN-TEST-1 - Reason: Adverse reaction", event.getDescription());
    }

    @Test
    void eprescribeTransactionSucceedsOnAcceptedStatus() {
        logger.logEprescribeTransaction(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "NewRx", "1234567", "accepted", "10.0.0.4");

        AuditEvent event = savedEvent();
        assertEquals(AuditAction.EXPORT, event.getAction());
        assertEquals("E-prescribe NewRx to pharmacy 1234567 for patient MRN-TEST-1 - Status: accepted",
                event.getDescription());
        assertTrue(event.getSuccess());
    }

    @Test
    void eprescribeTransactionSucceedsOnSuccessStatus() {
        logger.logEprescribeTransaction(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "RefillRx", "1234567", "SUCCESS", "10.0.0.4");

        assertTrue(savedEvent().getSuccess());
    }

    @Test
    void eprescribeTransactionFailsOnRejectedStatus() {
        logger.logEprescribeTransaction(7L, "PHYSICIAN", 11L, "MRN-TEST-1", 99L,
                "NewRx", "1234567", "REJECTED", "10.0.0.4");

        assertFalse(savedEvent().getSuccess());
    }

    @Test
    void pdmpCheckIsReadOnPatientWithoutResourceId() {
        logger.logPdmpCheck(7L, "PHYSICIAN", 11L, "MRN-TEST-1", "NY", "10.0.0.5");

        AuditEvent event = savedEvent();
        assertEquals(AuditAction.READ, event.getAction());
        assertEquals("Patient", event.getResourceType());
        assertNull(event.getResourceId());
        assertEquals("PDMP check for patient MRN-TEST-1 in state NY", event.getDescription());
    }

    @Test
    void medicationHistoryAccessRecordsSourceAndCount() {
        logger.logMedicationHistoryAccess(7L, "PHARMACIST", 11L, "MRN-TEST-1", "Surescripts", 12, "10.0.0.6");

        AuditEvent event = savedEvent();
        assertEquals(AuditAction.READ, event.getAction());
        assertEquals("MedicationHistory", event.getResourceType());
        assertEquals("Accessed medication history for patient MRN-TEST-1 from Surescripts (12 records)",
                event.getDescription());
    }
}
