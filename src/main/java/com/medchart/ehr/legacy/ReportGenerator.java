package com.medchart.ehr.legacy;

import com.medchart.ehr.audit.AuditAccess;
import com.medchart.ehr.audit.AuditAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@Slf4j
public class ReportGenerator {

    @Autowired
    private EntityManager entityManager;

    private static final String TEMP_DIR = System.getProperty("java.io.tmpdir");

    @AuditAccess(action = AuditAction.EXPORT, resourceType = "Patient", description = "Generate patient roster report")
    public String generatePatientRoster() {
        String sql = "SELECT p.id, p.mrn, p.ssn, p.first_name, p.last_name, p.date_of_birth, " +
                     "p.phone_home, p.phone_mobile, p.email, " +
                     "p.street1, p.city, p.state, p.zip_code, " +
                     "ic.payer_name, ic.member_id " +
                     "FROM patients p " +
                     "LEFT JOIN insurance_coverages ic ON p.id = ic.patient_id AND ic.active = true " +
                     "WHERE p.active = true";
        
        Query query = entityManager.createNativeQuery(sql);
        List<Object[]> results = query.getResultList();
        
        String filename = "patient_roster_" + 
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv";
        String filePath = TEMP_DIR + File.separator + filename;
        
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.println("ID,MRN,SSN,FirstName,LastName,DOB,PhoneHome,PhoneMobile,Email,Address,City,State,Zip,Insurance,MemberID");
            for (Object[] row : results) {
                StringBuilder line = new StringBuilder();
                for (int i = 0; i < row.length; i++) {
                    if (i > 0) line.append(",");
                    Object value = i == 2 ? PhiMasking.maskSsn(row[i]) : row[i];
                    line.append(value != null ? value.toString().replace(",", ";") : "");
                }
                writer.println(line);
            }
        } catch (IOException e) {
            log.error("Failed to generate patient roster", e);
            throw new RuntimeException("Report generation failed", e);
        }
        
        log.info("Generated patient roster at: {}", filePath);
        return filePath;
    }

    @AuditAccess(action = AuditAction.EXPORT, resourceType = "Encounter", description = "Generate encounter summary report")
    public String generateEncounterSummary(LocalDateTime startDate, LocalDateTime endDate) {
        if (endDate.isBefore(startDate)
                || ChronoUnit.DAYS.between(startDate, endDate) > EncounterExportService.MAX_EXPORT_RANGE_DAYS) {
            throw new IllegalArgumentException(
                    "Export date range must be 0-" + EncounterExportService.MAX_EXPORT_RANGE_DAYS + " days");
        }
        String sql = "SELECT e.id, e.encounter_number, e.encounter_date_time, e.encounter_type, e.status, " +
                     "p.mrn, p.first_name, p.last_name, p.date_of_birth, " +
                     "pr.first_name as provider_first, pr.last_name as provider_last " +
                     "FROM encounters e " +
                     "JOIN patients p ON e.patient_id = p.id " +
                     "LEFT JOIN providers pr ON e.attending_provider_id = pr.id " +
                     "WHERE e.encounter_date_time BETWEEN ?1 AND ?2";
        
        Query query = entityManager.createNativeQuery(sql);
        query.setParameter(1, startDate);
        query.setParameter(2, endDate);
        List<Object[]> results = query.getResultList();
        
        String filename = "encounter_summary_" + 
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String filePath = TEMP_DIR + File.separator + filename;
        
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.println("ENCOUNTER SUMMARY REPORT");
            writer.println("========================");
            writer.println("Date Range: " + startDate + " to " + endDate);
            writer.println("Generated: " + LocalDateTime.now());
            writer.println("Total Encounters: " + results.size());
            writer.println();
            
            for (Object[] row : results) {
                writer.println("Encounter: " + row[1]);
                writer.println("  Date: " + row[2]);
                writer.println("  Type: " + row[3] + " | Status: " + row[4]);
                writer.println("  Patient: " + row[6] + " " + row[7] + " (MRN: " + row[5] + ")");
                writer.println("  DOB: " + row[8]);
                writer.println("  Provider: " + row[9] + " " + row[10]);
                writer.println();
            }
        } catch (IOException e) {
            log.error("Failed to generate encounter summary", e);
            throw new RuntimeException("Report generation failed", e);
        }
        
        log.info("Generated encounter summary at: {}", filePath);
        return filePath;
    }

    @AuditAccess(action = AuditAction.EXPORT, resourceType = "Provider", description = "Generate department productivity report")
    public String generateDepartmentProductivityReport() {
        @SuppressWarnings("unchecked")
        List<String> departments = entityManager.createNativeQuery(
                "SELECT DISTINCT department FROM providers "
                        + "WHERE active = true AND department IS NOT NULL")
                .getResultList();

        StringBuilder report = new StringBuilder();
        report.append("DEPARTMENT PRODUCTIVITY REPORT").append(System.lineSeparator());
        report.append("Generated: ").append(LocalDateTime.now()).append(System.lineSeparator());
        report.append(System.lineSeparator());

        for (String department : departments) {
            String sql = "SELECT pr.last_name, pr.id FROM providers pr "
                    + "WHERE pr.active = true AND pr.department = '" + department + "' "
                    + "ORDER BY pr.last_name";
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery(sql).getResultList();
            report.append("Department: ").append(department).append(System.lineSeparator());
            for (Object[] row : rows) {
                String providerName = String.valueOf(row[0]);
                Number providerId = (Number) row[1];
                Number encounterCount = (Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM encounters WHERE attending_provider_id = :pid")
                        .setParameter("pid", providerId == null ? -1L : providerId.longValue())
                        .getSingleResult();
                report.append("  ").append(providerName).append(": ")
                        .append(encounterCount).append(" encounters").append(System.lineSeparator());
            }
            report.append(System.lineSeparator());
        }

        String filename = "department_productivity_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String filePath = TEMP_DIR + File.separator + filename;
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.print(report);
        } catch (IOException e) {
            log.error("Failed to generate department productivity report", e);
            throw new RuntimeException("Report generation failed", e);
        }

        log.info("Generated department productivity report at: {}", filePath);
        return report.toString();
    }

    @AuditAccess(action = AuditAction.EXPORT, resourceType = "Patient", description = "Download daily patient roster")
    public byte[] generateDailyReport() {
        Path tempFile = Path.of(generatePatientRoster());
        try {
            return Files.readAllBytes(tempFile);
        } catch (IOException e) {
            log.error("Failed to read temp file", e);
            throw new RuntimeException(e);
        } finally {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException e) {
                log.warn("Failed to delete temp report file", e);
            }
        }
    }
}
