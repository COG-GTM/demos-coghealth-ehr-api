package com.medchart.ehr.legacy;

import com.medchart.ehr.audit.AuditAction;
import com.medchart.ehr.audit.PatientAccessLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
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
    private EncounterExportService exportService;

    @Test
    void dateRangeExportLogsBulkAccessWithRecordCount() {
        Query query = mock(Query.class);
        when(query.getResultList()).thenReturn(List.<Object[]>of(
                new Object[] {1L, "ENC-TEST-1", "OFFICE_VISIT", "COMPLETED", "2026-01-05T09:00",
                        "MRN-TEST-1", "Ana", "Sample", "1980-02-03"},
                new Object[] {2L, "ENC-TEST-2", "OFFICE_VISIT", "SCHEDULED", "2026-01-06T09:00",
                        "MRN-TEST-2", "Ben", "Sample", "1981-03-04"}));
        when(entityManager.createNativeQuery(contains("FROM encounters e"))).thenReturn(query);

        String csv = new String(exportService.exportEncountersForDateRange(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)), StandardCharsets.UTF_8);

        assertTrue(csv.contains("ENC-TEST-2"));
        verify(patientAccessLogger).logBulkAccess(isNull(), eq("system"), eq(AuditAction.EXPORT), eq("Encounter"),
                eq(2), eq("Export encounters for date range 2026-01-01 to 2026-01-31"), isNull());
    }

    @Test
    void patientHistoryExportLogsBulkAccessWithEncounterCount() {
        Query patientQuery = mock(Query.class);
        when(patientQuery.getSingleResult()).thenReturn(
                new Object[] {"MRN-TEST-1", "Ana", "Sample", null, "1980-02-03"});
        Query encounterQuery = mock(Query.class);
        when(encounterQuery.getResultList()).thenReturn(List.<Object[]>of(
                new Object[] {1L, "ENC-TEST-1", 11L, "OFFICE_VISIT", "COMPLETED", "2026-01-05T09:00"}));
        when(entityManager.createNativeQuery(contains("FROM patients"))).thenReturn(patientQuery);
        when(entityManager.createNativeQuery(contains("FROM encounters"))).thenReturn(encounterQuery);

        exportService.exportPatientEncounterHistory(11L);

        verify(patientAccessLogger).logBulkAccess(isNull(), eq("system"), eq(AuditAction.EXPORT), eq("Encounter"),
                eq(1), eq("Export patient encounter history"), isNull());
    }
}
