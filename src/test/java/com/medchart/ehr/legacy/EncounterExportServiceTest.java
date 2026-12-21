package com.medchart.ehr.legacy;

import com.medchart.ehr.audit.AuditAction;
import com.medchart.ehr.audit.PatientAccessLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EncounterExportServiceTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private PatientAccessLogger patientAccessLogger;

    @InjectMocks
    private EncounterExportService encounterExportService;

    private Query queryReturning(List<?> rows) {
        Query query = mock(Query.class);
        when(query.getResultList()).thenReturn(rows);
        return query;
    }

    @Test
    void dateRangeExportAuditsBulkAccessWithRecordCount() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        Query query = queryReturning(List.<Object[]>of(
                new Object[] {1L, "ENC-TEST-1", "OFFICE_VISIT", "COMPLETED", "2026-01-05", "MRN-TEST-1", "Ana", "Sample", "1980-02-03"},
                new Object[] {2L, "ENC-TEST-2", "OFFICE_VISIT", "COMPLETED", "2026-01-06", "MRN-TEST-2", "Ben", "Sample", "1981-03-04"}));
        when(entityManager.createNativeQuery(contains("FROM encounters e"))).thenReturn(query);

        encounterExportService.exportEncountersForDateRange(start, end);

        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("Encounter"), eq(2), eq("Encounter CSV export for 2026-01-01 to 2026-01-31"), any());
    }

    @Test
    void patientHistoryExportAuditsPatientIdWithoutIdentifiers() {
        Query patientQuery = mock(Query.class);
        when(patientQuery.getSingleResult()).thenReturn(
                new Object[] {"MRN-TEST-1", "Ana", "Sample", "000-00-0000", "1980-02-03"});
        Query encounterQuery = queryReturning(List.<Object[]>of(
                new Object[] {1L, "ENC-TEST-1", null, "OFFICE_VISIT", "COMPLETED", "2026-01-05"}));
        when(entityManager.createNativeQuery(contains("FROM patients"))).thenReturn(patientQuery);
        when(entityManager.createNativeQuery(contains("FROM encounters"))).thenReturn(encounterQuery);

        encounterExportService.exportPatientEncounterHistory(42L);

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(patientAccessLogger).logAccess(eq("system"), eq("System User"), eq(42L), isNull(),
                eq(AuditAction.EXPORT), eq("Encounter"), reason.capture(), any(), isNull());
        assertTrue(reason.getValue().startsWith("Patient encounter history export"));
        assertFalse(reason.getValue().contains("000-00-0000"));
        assertFalse(reason.getValue().contains("MRN-TEST-1"));
    }

    @Test
    void patientHistoryExportAuditsPatientReadEvenIfEncounterQueryFails() {
        Query patientQuery = mock(Query.class);
        when(patientQuery.getSingleResult()).thenReturn(
                new Object[] {"MRN-TEST-1", "Ana", "Sample", "000-00-0000", "1980-02-03"});
        Query encounterQuery = mock(Query.class);
        when(encounterQuery.getResultList()).thenThrow(new IllegalStateException("db down"));
        when(entityManager.createNativeQuery(contains("FROM patients"))).thenReturn(patientQuery);
        when(entityManager.createNativeQuery(contains("FROM encounters"))).thenReturn(encounterQuery);

        assertThrows(IllegalStateException.class, () -> encounterExportService.exportPatientEncounterHistory(42L));

        verify(patientAccessLogger).logAccess(eq("system"), eq("System User"), eq(42L), isNull(),
                eq(AuditAction.EXPORT), eq("Encounter"), any(), any(), isNull());
    }

    @Test
    void allPatientsFileExportAuditsBulkAccess() throws Exception {
        Query query = queryReturning(List.<Object[]>of(new Object[12]));
        when(entityManager.createNativeQuery(contains("FROM patients"))).thenReturn(query);
        Path file = Files.createTempFile("patients_export_test", ".csv");
        try {
            encounterExportService.exportAllPatientsToFile(file.toString());
        } finally {
            Files.deleteIfExists(file);
        }

        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("Patient"), eq(1), eq("Active patient file export"), any());
    }
}
