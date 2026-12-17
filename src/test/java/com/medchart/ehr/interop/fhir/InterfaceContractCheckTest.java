package com.medchart.ehr.interop.fhir;

import com.medchart.ehr.legacy.DepartmentMapping;
import com.medchart.ehr.legacy.HrExportReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.medchart.ehr.interop.fhir.FhirR4ExportServiceTest.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InterfaceContractCheckTest {

    @TempDir
    Path reportDir;

    private HrExportReader reader;
    private InterfaceContractCheck check;
    private String previousReportDir;

    @BeforeEach
    void setUp() {
        previousReportDir = System.getProperty(InterfaceContractCheck.REPORT_DIR_PROPERTY);
        System.setProperty(InterfaceContractCheck.REPORT_DIR_PROPERTY, reportDir.toString());
        reader = mock(HrExportReader.class);
        check = new InterfaceContractCheck(reader, new DepartmentMapping(), new FhirR4ExportService(),
                new FhirR4ContractValidator());
    }

    @AfterEach
    void tearDown() {
        if (previousReportDir == null) {
            System.clearProperty(InterfaceContractCheck.REPORT_DIR_PROPERTY);
        } else {
            System.setProperty(InterfaceContractCheck.REPORT_DIR_PROPERTY, previousReportDir);
        }
    }

    @Test
    void runFlagsUnknownCostCentersDuplicatesAndContractErrors() throws Exception {
        when(reader.read("20261001")).thenReturn(List.of(
                record("T010", "Sample", "Ana", "0000000010", "CC-200-5410", "2026-10-14", "2026-10-14"),
                record("T011", "Sample", "Ana", "", "CC-999-0000", "2026-10-20", ""),
                record("T012", "Other", "Bo", "0000000012", "CC-200-5411", "", "")));

        InterfaceContractReport report = check.run("20261001");

        assertEquals("hr-pto-sync", report.getJob());
        assertEquals("interfaces/hr/export/workday_pto_export_20261001.csv", report.getExportFile());
        assertEquals(3, report.getRecords());
        assertEquals(11, report.getResources());
        assertEquals(List.of("T011"), report.getUnknownCostCenters().get("CC-999-0000"));
        assertEquals(List.of("T010", "T011"), report.getDuplicatePractitioners().get("SAMPLE ANA"));
        assertTrue(report.getErrors().stream().anyMatch(f -> f.getLocation().equals("PractitionerRole.organization")));
        assertTrue(report.getErrors().stream().anyMatch(f -> f.getLocation().equals("Slot.start")));
        assertFalse(report.isPassed());
        assertEquals("FAIL", report.getStatus());

        assertTrue(Files.exists(reportDir.resolve("report.json")));
        String md = Files.readString(reportDir.resolve("report.md"));
        assertTrue(md.contains("- Result: **FAIL**"));
        assertTrue(md.contains("| CC-999-0000 | T011 | AE – Unknown department for cost center CC-999-0000 |"));
        assertTrue(md.contains("| SAMPLE ANA | T010, T011 |"));
        assertTrue(Files.exists(reportDir.resolve("resources").resolve("Slot-T011-pto.json")));
        assertEquals(InterfaceContractCheck.reportDir(), reportDir);
    }

    @Test
    void practitionerKeyNormalizesNames() {
        assertEquals("OBRIEN SEAN", InterfaceContractCheck.practitionerKey(
                record("T020", "O'Brien", "Sean", null, "CC-200-5410", "", "")));
    }

    @Test
    void markdownForCleanReportStatesPass() {
        InterfaceContractReport report = new InterfaceContractReport();
        report.setJob("hr-pto-sync");
        report.setExportFile("interfaces/hr/export/workday_pto_export_20261001.csv");
        report.setRecords(1);
        report.setResources(3);

        String md = InterfaceContractCheck.toMarkdown(report);

        assertTrue(report.isPassed());
        assertTrue(md.startsWith("# Interface contract report: hr-pto-sync"));
        assertTrue(md.contains("- Result: **PASS** (0 FHIR errors, 0 warnings, 0 unknown cost centers, 0 duplicate practitioners)"));
        assertTrue(md.contains("All cost centers resolve to a department."));
        assertTrue(md.contains("No duplicate practitioners."));
        assertTrue(md.contains("No findings."));
    }

    @Test
    void markdownEscapesFindingMessages() {
        InterfaceContractReport report = new InterfaceContractReport();
        report.getFindings().add(new ContractFinding("Slot/T1-pto", "WARNING", "Slot.comment", "a|b\nc"));

        String md = InterfaceContractCheck.toMarkdown(report);

        assertEquals(1, report.getWarningCount());
        assertEquals("PASS", report.getStatus());
        assertTrue(md.contains("| Slot/T1-pto | WARNING | Slot.comment | a\\|b c |"));
    }
}
