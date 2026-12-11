package com.medchart.ehr.security;

import com.medchart.ehr.config.JwtTokenProvider;
import com.medchart.ehr.config.SecurityConfig;
import com.medchart.ehr.controller.AuthController;
import com.medchart.ehr.controller.EncounterController;
import com.medchart.ehr.controller.LegacyExportController;
import com.medchart.ehr.controller.PatientController;
import com.medchart.ehr.domain.auth.User;
import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.dto.PatientDTO;
import com.medchart.ehr.legacy.EncounterExportService;
import com.medchart.ehr.legacy.ReportGenerator;
import com.medchart.ehr.repository.PatientRepository;
import com.medchart.ehr.repository.UserRepository;
import com.medchart.ehr.service.EncounterService;
import com.medchart.ehr.service.PatientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        LegacyExportController.class, PatientController.class, EncounterController.class, AuthController.class})
@Import({SecurityConfig.class, PatientAccessGuard.class})
class ApiAccessControlTest {

    private static final String ADMIN_TOKEN = "admin-token";
    private static final String PROVIDER_TOKEN = "provider-token";
    private static final String UNLINKED_TOKEN = "unlinked-token";
    private static final String DISABLED_TOKEN = "disabled-token";
    private static final String EXPIRED_TOKEN = "expired-token";
    private static final long OWN_PROVIDER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean private JwtTokenProvider tokenProvider;
    @MockBean private UserDetailsService userDetailsService;
    @MockBean private UserRepository userRepository;
    @MockBean private PatientRepository patientRepository;
    @MockBean private PatientService patientService;
    @MockBean private EncounterService encounterService;
    @MockBean private EncounterExportService encounterExportService;
    @MockBean private ReportGenerator reportGenerator;

    @BeforeEach
    void setUp() {
        registerToken(ADMIN_TOKEN, user("admin", User.Role.ADMIN, null));
        registerToken(PROVIDER_TOKEN, user("dr-own", User.Role.PROVIDER, OWN_PROVIDER_ID));
        registerToken(UNLINKED_TOKEN, user("self-registered", User.Role.PROVIDER, null));
        User disabledAdmin = user("disabled-admin", User.Role.ADMIN, null);
        disabledAdmin.setEnabled(false);
        registerToken(DISABLED_TOKEN, disabledAdmin);
        User expiredAdmin = user("expired-admin", User.Role.ADMIN, null);
        expiredAdmin.setCredentialsNonExpired(false);
        registerToken(EXPIRED_TOKEN, expiredAdmin);

        when(reportGenerator.generateDailyReport()).thenReturn("ID,MRN,SSN\n".getBytes());
        when(encounterExportService.exportPatientEncounterHistory(any())).thenReturn("history".getBytes());
        when(encounterService.findByPatientId(any())).thenReturn(Collections.emptyList());
        when(encounterService.findByProviderId(any())).thenReturn(Collections.emptyList());
        when(patientService.getPatientById(any())).thenReturn(new PatientDTO());
        when(patientRepository.countCareRelationships(1L, OWN_PROVIDER_ID)).thenReturn(1L);
        when(patientRepository.countCareRelationships(2L, OWN_PROVIDER_ID)).thenReturn(0L);
    }

    @Test
    void anonymousCannotDownloadSsnExports() throws Exception {
        mockMvc.perform(get("/v1/export/reports/daily")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/export/patient/1/encounters")).andExpect(status().isUnauthorized());
        verify(reportGenerator, never()).generateDailyReport();
        verify(encounterExportService, never()).exportPatientEncounterHistory(any());
    }

    @Test
    void anonymousCannotReadPatientOrEncounterRoutes() throws Exception {
        mockMvc.perform(get("/v1/patients/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/patients/search").param("q", "a")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/encounters/patient/1")).andExpect(status().isUnauthorized());
        verify(patientService, never()).getPatientById(any());
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        when(tokenProvider.getUsernameFromToken("forged")).thenThrow(new IllegalArgumentException("bad signature"));
        mockMvc.perform(get("/v1/patients/1").header(HttpHeaders.AUTHORIZATION, "Bearer forged"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerStaysPublic() throws Exception {
        when(userRepository.existsByUsername("taken")).thenReturn(true);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"taken\",\"email\":\"taken@example.test\",\"password\":\"unused-pw\","
                                + "\"firstName\":\"Test\",\"lastName\":\"User\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportsRequireAdminRole() throws Exception {
        mockMvc.perform(get("/v1/export/reports/daily").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/export/reports/daily").header(HttpHeaders.AUTHORIZATION, "Bearer " + ADMIN_TOKEN))
                .andExpect(status().isOk());
    }

    @Test
    void exportDateRangeIsBounded() throws Exception {
        when(encounterExportService.exportEncountersForDateRange(any(), any()))
                .thenThrow(new IllegalArgumentException("Export date range must be 0-31 days"));
        mockMvc.perform(get("/v1/export/encounters")
                        .param("startDate", "2020-01-01").param("endDate", "2024-12-31")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ADMIN_TOKEN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void providerOnlySeesOwnPatients() throws Exception {
        mockMvc.perform(get("/v1/patients/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/patients/2").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/encounters/patient/2").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/patients/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + UNLINKED_TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/patients/2").header(HttpHeaders.AUTHORIZATION, "Bearer " + ADMIN_TOKEN))
                .andExpect(status().isOk());
    }

    @Test
    void providerOnlySeesOwnEncounterList() throws Exception {
        mockMvc.perform(get("/v1/encounters/provider/" + OWN_PROVIDER_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/encounters/provider/3").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void disabledAccountTokenIsRejected() throws Exception {
        mockMvc.perform(get("/v1/export/reports/daily").header(HttpHeaders.AUTHORIZATION, "Bearer " + DISABLED_TOKEN))
                .andExpect(status().isUnauthorized());
        verify(reportGenerator, never()).generateDailyReport();
    }

    @Test
    void expiredCredentialsTokenIsRejected() throws Exception {
        mockMvc.perform(get("/v1/export/reports/daily").header(HttpHeaders.AUTHORIZATION, "Bearer " + EXPIRED_TOKEN))
                .andExpect(status().isUnauthorized());
        verify(reportGenerator, never()).generateDailyReport();
    }

    @Test
    void encounterResponseOmitsPatientSsn() throws Exception {
        Patient patient = new Patient();
        patient.setId(1L);
        patient.setSsn("000-12-3456");
        Encounter encounter = new Encounter();
        encounter.setId(5L);
        encounter.setPatient(patient);
        when(encounterService.findByIdWithDetails(5L)).thenReturn(Optional.of(encounter));

        mockMvc.perform(get("/v1/encounters/5").header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("3456"))));
    }

    @Test
    void encounterCreateCannotOverwriteExistingEncounter() throws Exception {
        mockMvc.perform(post("/v1/encounters")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + PROVIDER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":99,\"version\":3,\"patient\":{\"id\":1}}"))
                .andExpect(status().isOk());
        ArgumentCaptor<Encounter> saved = ArgumentCaptor.forClass(Encounter.class);
        verify(encounterService).create(saved.capture());
        assertThat(saved.getValue().getId()).isNull();
        assertThat(saved.getValue().getVersion()).isNull();
    }

    private void registerToken(String token, User user) {
        when(tokenProvider.getUsernameFromToken(token)).thenReturn(user.getUsername());
        when(tokenProvider.validateToken(eq(token), any())).thenReturn(true);
        when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);
    }

    private static User user(String username, User.Role role, Long providerId) {
        return User.builder()
                .username(username)
                .password("unused")
                .email(username + "@example.test")
                .firstName("Test")
                .lastName("User")
                .roles(Set.of(role))
                .providerId(providerId)
                .enabled(true)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .build();
    }
}
