package com.medchart.ehr.controller;

import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.encounter.EncounterStatus;
import com.medchart.ehr.domain.encounter.EncounterType;
import com.medchart.ehr.domain.patient.Address;
import com.medchart.ehr.domain.patient.Gender;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.domain.provider.Provider;
import com.medchart.ehr.domain.provider.ProviderType;
import com.medchart.ehr.service.EncounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EncounterControllerResponseTest {

    private static final String FAKE_SSN = "000-00-0000";

    private final EncounterService encounterService = mock(EncounterService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new EncounterController(encounterService)).build();
    }

    @Test
    void encounterDetailDoesNotExposePatientSsnOrContactDetails() throws Exception {
        when(encounterService.findByIdForProvider(eq(1L), any())).thenReturn(Optional.of(encounter()));

        mockMvc.perform(get("/v1/encounters/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encounterNumber").value("ENC-TEST-000001"))
                .andExpect(jsonPath("$.patient.mrn").value("MRN-TEST-1"))
                .andExpect(jsonPath("$.patient.lastName").value("Patient"))
                .andExpect(jsonPath("$.attendingProvider.lastName").value("Provider"))
                .andExpect(jsonPath("$.version").value(4))
                .andExpect(jsonPath("$.createdBy").value("test-user"))
                .andExpect(jsonPath("$.patient.version").value(2))
                .andExpect(jsonPath("$.attendingProvider.version").value(5))
                .andExpect(jsonPath("$.patient.ssn").doesNotExist())
                .andExpect(jsonPath("$.patient.email").doesNotExist())
                .andExpect(jsonPath("$.patient.phoneHome").doesNotExist())
                .andExpect(jsonPath("$.patient.address").doesNotExist())
                .andExpect(jsonPath("$.patient.race").doesNotExist())
                .andExpect(content().string(not(containsString(FAKE_SSN))));
    }

    @Test
    void encounterListsDoNotExposePatientSsn() throws Exception {
        when(encounterService.findByPatientId(7L)).thenReturn(List.of(encounter()));
        when(encounterService.findByStatus(EncounterStatus.SCHEDULED)).thenReturn(List.of(encounter()));

        mockMvc.perform(get("/v1/encounters/patient/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patient.mrn").value("MRN-TEST-1"))
                .andExpect(jsonPath("$[0].patient.ssn").doesNotExist())
                .andExpect(content().string(not(containsString(FAKE_SSN))));

        mockMvc.perform(get("/v1/encounters/status/SCHEDULED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patient.ssn").doesNotExist())
                .andExpect(content().string(not(containsString(FAKE_SSN))));
    }

    private static Encounter encounter() {
        Patient patient = Patient.builder()
                .id(7L)
                .mrn("MRN-TEST-1")
                .ssn(FAKE_SSN)
                .firstName("Test")
                .lastName("Patient")
                .dateOfBirth(LocalDate.of(1980, 1, 1))
                .gender(Gender.UNKNOWN)
                .email("patient@example.test")
                .phoneHome("555-0100")
                .address(Address.builder().street1("1 Test St").city("Testville").state("TS").zipCode("00000").build())
                .race("test-race")
                .version(2L)
                .build();
        Provider provider = Provider.builder()
                .id(3L)
                .npi("0000000000")
                .firstName("Test")
                .lastName("Provider")
                .providerType(ProviderType.values()[0])
                .version(5L)
                .build();
        return Encounter.builder()
                .id(1L)
                .encounterNumber("ENC-TEST-000001")
                .patient(patient)
                .attendingProvider(provider)
                .encounterType(EncounterType.values()[0])
                .status(EncounterStatus.SCHEDULED)
                .encounterDateTime(LocalDateTime.of(2026, 1, 1, 9, 0))
                .createdBy("test-user")
                .version(4L)
                .build();
    }
}
