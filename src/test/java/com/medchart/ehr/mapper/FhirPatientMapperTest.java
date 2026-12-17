package com.medchart.ehr.mapper;

import com.medchart.ehr.domain.patient.Address;
import com.medchart.ehr.domain.patient.Gender;
import com.medchart.ehr.domain.patient.MaritalStatus;
import com.medchart.ehr.domain.patient.Patient;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("unchecked")
class FhirPatientMapperTest {

    private final FhirPatientMapper mapper = new FhirPatientMapper();

    private Patient fullPatient() {
        return Patient.builder()
                .id(42L)
                .mrn("MRN-TEST-42")
                .ssn("000-00-0000")
                .firstName("Ana")
                .middleName("Lee")
                .lastName("Sample")
                .gender(Gender.FEMALE)
                .dateOfBirth(LocalDate.of(1980, 2, 3))
                .phoneHome("555-0100")
                .phoneMobile("555-0101")
                .email("ana@example.test")
                .address(Address.builder().street1("1 Test St").street2("Apt 2").city("Testville")
                        .state("NY").zipCode("00000").country("USA").build())
                .maritalStatus(MaritalStatus.MARRIED)
                .deceased(true)
                .deceasedDate(LocalDateTime.of(2025, 1, 1, 8, 30))
                .build();
    }

    @Test
    void toFhirResourceMapsAllPopulatedFields() {
        Map<String, Object> fhir = mapper.toFhirResource(fullPatient());

        assertEquals("Patient", fhir.get("resourceType"));
        assertEquals("42", fhir.get("id"));
        assertEquals("female", fhir.get("gender"));
        assertEquals("1980-02-03", fhir.get("birthDate"));
        assertEquals(true, fhir.get("active"));
        assertEquals(true, fhir.get("deceasedBoolean"));
        assertEquals("2025-01-01T08:30", fhir.get("deceasedDateTime"));

        List<Map<String, Object>> ids = (List<Map<String, Object>>) fhir.get("identifier");
        assertEquals("http://hospital.example.org/mrn", ids.get(0).get("system"));
        assertEquals("MRN-TEST-42", ids.get(0).get("value"));
        assertEquals("official", ids.get(0).get("use"));
        assertEquals("http://hl7.org/fhir/sid/us-ssn", ids.get(1).get("system"));
        assertEquals("secondary", ids.get(1).get("use"));

        Map<String, Object> name = ((List<Map<String, Object>>) fhir.get("name")).get(0);
        assertEquals("Sample", name.get("family"));
        assertEquals(List.of("Ana", "Lee"), name.get("given"));

        List<Map<String, Object>> telecom = (List<Map<String, Object>>) fhir.get("telecom");
        assertEquals(3, telecom.size());
        assertEquals("home", telecom.get(0).get("use"));
        assertEquals("mobile", telecom.get(1).get("use"));
        assertEquals("email", telecom.get(2).get("system"));

        Map<String, Object> address = ((List<Map<String, Object>>) fhir.get("address")).get(0);
        assertEquals(List.of("1 Test St", "Apt 2"), address.get("line"));
        assertEquals("Testville", address.get("city"));
        assertEquals("NY", address.get("state"));
        assertEquals("00000", address.get("postalCode"));
        assertEquals("US", address.get("country"));

        Map<String, Object> marital = (Map<String, Object>) fhir.get("maritalStatus");
        Map<String, Object> coding = ((List<Map<String, Object>>) marital.get("coding")).get(0);
        assertEquals("M", coding.get("code"));
    }

    @Test
    void toFhirResourceHandlesMinimalPatient() {
        Patient patient = Patient.builder().id(1L).mrn("MRN-TEST-1").firstName("Bo").lastName("Sample")
                .active(false).build();

        Map<String, Object> fhir = mapper.toFhirResource(patient);

        assertEquals("unknown", fhir.get("gender"));
        assertEquals(false, fhir.get("active"));
        assertFalse(fhir.containsKey("birthDate"));
        assertFalse(fhir.containsKey("address"));
        assertFalse(fhir.containsKey("deceasedBoolean"));
        assertFalse(fhir.containsKey("maritalStatus"));
        assertTrue(((List<?>) fhir.get("telecom")).isEmpty());
        List<Map<String, Object>> ids = (List<Map<String, Object>>) fhir.get("identifier");
        assertEquals("", ids.get(1).get("value"));
        Map<String, Object> name = ((List<Map<String, Object>>) fhir.get("name")).get(0);
        assertEquals(List.of("Bo"), name.get("given"));
    }

    @Test
    void genderAndMaritalStatusCodesMapped() {
        Patient patient = fullPatient();
        patient.setGender(Gender.MALE);
        patient.setMaritalStatus(MaritalStatus.SINGLE);
        assertEquals("male", mapper.toFhirResource(patient).get("gender"));
        patient.setGender(Gender.OTHER);
        patient.setMaritalStatus(MaritalStatus.SEPARATED);
        Map<String, Object> fhir = mapper.toFhirResource(patient);
        assertEquals("other", fhir.get("gender"));
        Map<String, Object> coding = ((List<Map<String, Object>>) ((Map<String, Object>) fhir.get("maritalStatus"))
                .get("coding")).get(0);
        assertEquals("UNK", coding.get("code"));
        patient.setGender(Gender.UNKNOWN);
        assertEquals("unknown", mapper.toFhirResource(patient).get("gender"));
    }

    @Test
    void fromFhirResourceRoundTripsCoreFields() {
        Patient patient = mapper.fromFhirResource(mapper.toFhirResource(fullPatient()));

        assertEquals("MRN-TEST-42", patient.getMrn());
        assertEquals("000-00-0000", patient.getSsn());
        assertEquals("Ana", patient.getFirstName());
        assertEquals("Lee", patient.getMiddleName());
        assertEquals("Sample", patient.getLastName());
        assertEquals(Gender.FEMALE, patient.getGender());
        assertEquals(LocalDate.of(1980, 2, 3), patient.getDateOfBirth());
        assertTrue(patient.getActive());
    }

    @Test
    void fromFhirResourceDefaultsWhenFieldsMissing() {
        Map<String, Object> fhir = new HashMap<>();
        fhir.put("gender", "Unknown");
        fhir.put("name", List.of(Map.of("family", "Sample")));

        Patient patient = mapper.fromFhirResource(fhir);

        assertNull(patient.getMrn());
        assertEquals("Sample", patient.getLastName());
        assertNull(patient.getFirstName());
        assertEquals(Gender.OTHER, patient.getGender());
        assertTrue(patient.getActive());
    }

    @Test
    void fromFhirResourceMapsMaleAndInactive() {
        Map<String, Object> fhir = new HashMap<>();
        fhir.put("gender", "male");
        fhir.put("active", false);
        fhir.put("identifier", List.of(Map.of("system", "urn:other", "value", "X")));
        fhir.put("name", List.of(Map.of("family", "Sample", "given", List.of("Bo"))));

        Patient patient = mapper.fromFhirResource(fhir);

        assertEquals(Gender.MALE, patient.getGender());
        assertFalse(patient.getActive());
        assertEquals("Bo", patient.getFirstName());
        assertNull(patient.getMiddleName());
        assertNull(patient.getMrn());
    }
}
