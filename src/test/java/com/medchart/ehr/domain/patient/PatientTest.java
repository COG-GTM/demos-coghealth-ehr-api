package com.medchart.ehr.domain.patient;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientTest {

    @Test
    void builderDefaultsToActiveNotDeceasedWithEmptyCollections() {
        Patient patient = Patient.builder().firstName("Test").lastName("Patient").build();
        assertTrue(patient.getActive());
        assertFalse(patient.getDeceased());
        assertTrue(patient.getIdentifiers().isEmpty());
        assertTrue(patient.getEmergencyContacts().isEmpty());
    }

    @Test
    void fullNameIncludesMiddleNameWhenPresent() {
        Patient patient = Patient.builder().firstName("Ana").middleName("Lee").lastName("Sample").build();
        assertEquals("Ana Lee Sample", patient.getFullName());
    }

    @Test
    void fullNameSkipsNullOrBlankMiddleName() {
        Patient patient = Patient.builder().firstName("Ana").lastName("Sample").build();
        assertEquals("Ana Sample", patient.getFullName());
        patient.setMiddleName("  ");
        assertEquals("Ana Sample", patient.getFullName());
    }

    @Test
    void addAndRemoveIdentifierMaintainsBackReference() {
        Patient patient = new Patient();
        patient.setIdentifiers(new java.util.ArrayList<>());
        PatientIdentifier identifier = PatientIdentifier.builder()
                .identifierType(IdentifierType.values()[0]).identifierValue("ID-1").build();

        patient.addIdentifier(identifier);
        assertEquals(1, patient.getIdentifiers().size());
        assertSame(patient, identifier.getPatient());

        patient.removeIdentifier(identifier);
        assertTrue(patient.getIdentifiers().isEmpty());
        assertNull(identifier.getPatient());
    }

    @Test
    void addEmergencyContactSetsBackReference() {
        Patient patient = Patient.builder().firstName("Ana").lastName("Sample").build();
        EmergencyContact contact = EmergencyContact.builder().firstName("Bo").lastName("Sample").build();

        patient.addEmergencyContact(contact);
        assertEquals(1, patient.getEmergencyContacts().size());
        assertSame(patient, contact.getPatient());
        assertEquals("Bo Sample", contact.getFullName());
    }
}
