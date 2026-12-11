package com.medchart.ehr.dto;

import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.encounter.EncounterPriority;
import com.medchart.ehr.domain.encounter.EncounterStatus;
import com.medchart.ehr.domain.encounter.EncounterType;
import com.medchart.ehr.domain.patient.Gender;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.domain.provider.Provider;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Encounter response body. Carries only the patient and provider fields the encounter views need;
 * never the patient's SSN, contact details, address or demographics.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncounterDTO {

    private Long id;
    private String encounterNumber;
    private PatientSummary patient;
    private ProviderSummary attendingProvider;
    private EncounterType encounterType;
    private EncounterStatus status;
    private LocalDateTime encounterDateTime;
    private LocalDateTime admitDateTime;
    private LocalDateTime dischargeDateTime;
    private String department;
    private String room;
    private String bed;
    private String chiefComplaint;
    private EncounterPriority priority;
    private String visitType;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private Long version;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PatientSummary {
        private Long id;
        private String mrn;
        private String firstName;
        private String middleName;
        private String lastName;
        private LocalDate dateOfBirth;
        private Gender gender;
        private Long version;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProviderSummary {
        private Long id;
        private String npi;
        private String firstName;
        private String lastName;
        private String credentials;
        private String specialty;
        private Long version;
    }

    public static EncounterDTO from(Encounter encounter) {
        Patient patient = encounter.getPatient();
        Provider provider = encounter.getAttendingProvider();
        return EncounterDTO.builder()
                .id(encounter.getId())
                .encounterNumber(encounter.getEncounterNumber())
                .patient(patient == null ? null : PatientSummary.builder()
                        .id(patient.getId())
                        .mrn(patient.getMrn())
                        .firstName(patient.getFirstName())
                        .middleName(patient.getMiddleName())
                        .lastName(patient.getLastName())
                        .dateOfBirth(patient.getDateOfBirth())
                        .gender(patient.getGender())
                        .version(patient.getVersion())
                        .build())
                .attendingProvider(provider == null ? null : ProviderSummary.builder()
                        .id(provider.getId())
                        .npi(provider.getNpi())
                        .firstName(provider.getFirstName())
                        .lastName(provider.getLastName())
                        .credentials(provider.getCredentials())
                        .specialty(provider.getSpecialty())
                        .version(provider.getVersion())
                        .build())
                .encounterType(encounter.getEncounterType())
                .status(encounter.getStatus())
                .encounterDateTime(encounter.getEncounterDateTime())
                .admitDateTime(encounter.getAdmitDateTime())
                .dischargeDateTime(encounter.getDischargeDateTime())
                .department(encounter.getDepartment())
                .room(encounter.getRoom())
                .bed(encounter.getBed())
                .chiefComplaint(encounter.getChiefComplaint())
                .priority(encounter.getPriority())
                .visitType(encounter.getVisitType())
                .notes(encounter.getNotes())
                .createdAt(encounter.getCreatedAt())
                .updatedAt(encounter.getUpdatedAt())
                .createdBy(encounter.getCreatedBy())
                .version(encounter.getVersion())
                .build();
    }
}
