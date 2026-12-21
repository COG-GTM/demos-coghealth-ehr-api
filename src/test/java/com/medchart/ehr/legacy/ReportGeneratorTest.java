package com.medchart.ehr.legacy;

import com.medchart.ehr.audit.AuditAction;
import com.medchart.ehr.audit.PatientAccessLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportGeneratorTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private PatientAccessLogger patientAccessLogger;

    @InjectMocks
    private ReportGenerator reportGenerator;

    private final List<Path> generated = new ArrayList<>();

    @AfterEach
    void cleanUp() throws IOException {
        for (Path p : generated) {
            Files.deleteIfExists(p);
        }
    }

    private Set<Path> tempFiles(String prefix) throws IOException {
        try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            return files.filter(p -> p.getFileName().toString().startsWith(prefix)).collect(Collectors.toSet());
        }
    }

    private Query queryReturning(List<?> rows) {
        Query query = mock(Query.class);
        when(query.getResultList()).thenReturn(rows);
        return query;
    }

    @Test
    void patientRosterWritesHeaderAndEscapesCommas() throws IOException {
        Query query = queryReturning(List.<Object[]>of(
                new Object[] {1L, "MRN-TEST-1", null, "Ana", "Sample, Jr", "1980-02-03"}));
        when(entityManager.createNativeQuery(contains("FROM patients p"))).thenReturn(query);

        Path file = Path.of(reportGenerator.generatePatientRoster());
        generated.add(file);

        List<String> lines = Files.readAllLines(file);
        assertTrue(lines.get(0).startsWith("ID,MRN,SSN,FirstName,LastName"));
        assertEquals("1,MRN-TEST-1,,Ana,Sample; Jr,1980-02-03", lines.get(1));
        assertEquals(2, lines.size());
        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("PatientRoster"), eq(1), eq("Patient roster report"), any());
    }

    @Test
    void dailyReportReturnsRosterBytes() throws IOException {
        Query query = queryReturning(List.<Object[]>of(new Object[] {2L, "MRN-TEST-2"}));
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);
        Set<Path> before = tempFiles("patient_roster_");

        byte[] content = reportGenerator.generateDailyReport();

        Set<Path> created = tempFiles("patient_roster_");
        created.removeAll(before);
        generated.addAll(created);
        assertEquals(1, created.size());
        assertArrayEquals(Files.readAllBytes(created.iterator().next()), content);
        assertTrue(new String(content, StandardCharsets.UTF_8).contains("2,MRN-TEST-2"));
        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("PatientRoster"), eq(1), eq("Patient roster report"), any());
    }

    @Test
    void encounterSummaryBindsDateRangeAndListsEncounters() throws IOException {
        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 1, 31, 23, 59);
        Query query = queryReturning(List.<Object[]>of(new Object[] {
                10L, "ENC-TEST-10", "2026-01-05T09:00", "OFFICE_VISIT", "COMPLETED",
                "MRN-TEST-1", "Ana", "Sample", "x", "1980-02-03", "Pat", "Provider"}));
        when(entityManager.createNativeQuery(contains("FROM encounters e"))).thenReturn(query);

        Path file = Path.of(reportGenerator.generateEncounterSummary(start, end));
        generated.add(file);

        verify(query).setParameter(1, start);
        verify(query).setParameter(2, end);
        String text = Files.readString(file);
        assertTrue(text.startsWith("ENCOUNTER SUMMARY REPORT"));
        assertTrue(text.contains("Date Range: " + start + " to " + end));
        assertTrue(text.contains("Total Encounters: 1"));
        assertTrue(text.contains("Encounter: ENC-TEST-10"));
        assertTrue(text.contains("  Type: OFFICE_VISIT | Status: COMPLETED"));
        assertTrue(text.contains("  Patient: Ana Sample (MRN: MRN-TEST-1)"));
        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("EncounterSummary"), eq(1), eq("Encounter summary report for " + start + " to " + end), any());
    }

    @Test
    void departmentProductivityCountsEncountersPerProvider() throws IOException {
        Query departments = queryReturning(List.of("Cardiology"));
        Query providers = queryReturning(List.<Object[]>of(
                new Object[] {"Alpha", 1L}, new Object[] {"Beta", null}));
        Query count = mock(Query.class);
        when(count.setParameter(eq("pid"), anyLong())).thenReturn(count);
        when(count.getSingleResult()).thenReturn(3L, 0L);
        when(entityManager.createNativeQuery(startsWith("SELECT DISTINCT department"))).thenReturn(departments);
        when(entityManager.createNativeQuery(startsWith("SELECT pr.last_name"))).thenReturn(providers);
        when(entityManager.createNativeQuery(startsWith("SELECT COUNT(*)"))).thenReturn(count);

        Set<Path> before = tempFiles("department_productivity_");

        String report = reportGenerator.generateDepartmentProductivityReport();

        Set<Path> created = tempFiles("department_productivity_");
        created.removeAll(before);
        generated.addAll(created);
        assertEquals(1, created.size());

        String nl = System.lineSeparator();
        assertTrue(report.startsWith("DEPARTMENT PRODUCTIVITY REPORT" + nl));
        assertTrue(report.contains("Department: Cardiology" + nl));
        assertTrue(report.contains("  Alpha: 3 encounters" + nl));
        assertTrue(report.contains("  Beta: 0 encounters" + nl));
        verify(count).setParameter("pid", 1L);
        verify(count).setParameter("pid", -1L);
        assertArrayEquals(report.getBytes(), Files.readAllBytes(created.iterator().next()));
        verify(patientAccessLogger).logBulkAccess(eq("system"), eq("System User"), eq(AuditAction.EXPORT),
                eq("DepartmentProductivity"), eq(2), eq("Department productivity report"), any());
    }

    @Test
    void patientRosterIsNotAuditedWhenQueryFails() {
        Query query = mock(Query.class);
        when(query.getResultList()).thenThrow(new IllegalStateException("db down"));
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> reportGenerator.generatePatientRoster());
        verify(patientAccessLogger, never()).logBulkAccess(anyString(), anyString(), any(), anyString(), anyInt(),
                anyString(), any());
    }
}
