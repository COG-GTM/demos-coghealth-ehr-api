package com.medchart.ehr.legacy;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExportPhiHardeningTest {

    private static final String SYNTHETIC_SSN = "900-00-1234";

    @Test
    void patientEncounterExportMasksSsn() {
        EntityManager entityManager = mock(EntityManager.class);
        Query patientQuery = mock(Query.class);
        Query encounterQuery = mock(Query.class);
        when(entityManager.createNativeQuery(anyString())).thenReturn(patientQuery, encounterQuery);
        when(patientQuery.getSingleResult())
                .thenReturn(new Object[]{"MRN-TEST-1", "Test", "Patient", SYNTHETIC_SSN, "2000-01-01"});
        when(encounterQuery.getResultList()).thenReturn(Collections.emptyList());

        EncounterExportService service = new EncounterExportService();
        ReflectionTestUtils.setField(service, "entityManager", entityManager);

        String export = new String(service.exportPatientEncounterHistory(1L), StandardCharsets.UTF_8);

        assertFalse(export.contains(SYNTHETIC_SSN));
        assertTrue(export.contains("SSN: ***-**-1234"));
    }

    @Test
    void encounterExportRejectsUnboundedDateRange() {
        EntityManager entityManager = mock(EntityManager.class);
        EncounterExportService service = new EncounterExportService();
        ReflectionTestUtils.setField(service, "entityManager", entityManager);

        assertThrows(IllegalArgumentException.class,
                () -> service.exportEncountersForDateRange(LocalDate.of(2000, 1, 1), LocalDate.of(2024, 12, 31)));
        assertThrows(IllegalArgumentException.class,
                () -> service.exportEncountersForDateRange(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 1, 1)));
        verify(entityManager, never()).createNativeQuery(anyString());
    }

    @Test
    void maskSsnKeepsOnlyLastFour() {
        assertEquals("***-**-1234", PhiMasking.maskSsn(SYNTHETIC_SSN));
        assertEquals("***-**-****", PhiMasking.maskSsn("12"));
        assertEquals("", PhiMasking.maskSsn(null));
    }
}
