package com.medchart.ehr.service;

import com.medchart.ehr.domain.encounter.Encounter;
import com.medchart.ehr.domain.encounter.EncounterStatus;
import com.medchart.ehr.domain.patient.Patient;
import com.medchart.ehr.repository.EncounterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EncounterServiceTest {

    private EncounterRepository repository;
    private EncounterService service;

    @BeforeEach
    void setUp() {
        repository = mock(EncounterRepository.class);
        service = new EncounterService(repository);
        when(repository.save(any(Encounter.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Encounter encounter(Long id) {
        Encounter enc = new Encounter();
        enc.setId(id);
        enc.setEncounterNumber("ENC-TEST-" + id);
        enc.setStatus(EncounterStatus.SCHEDULED);
        return enc;
    }

    @Test
    void createAssignsSequentialEncounterNumbersAndScheduledStatus() {
        Patient patient = Patient.builder().id(11L).firstName("Test").lastName("Patient").build();
        Encounter first = new Encounter();
        first.setPatient(patient);
        first.setStatus(EncounterStatus.COMPLETED);
        Encounter second = new Encounter();
        second.setPatient(patient);

        Encounter savedFirst = service.create(first);
        Encounter savedSecond = service.create(second);

        String year = String.valueOf(LocalDate.now().getYear());
        assertEquals(String.format("ENC-%s-%06d", year, 101), savedFirst.getEncounterNumber());
        assertEquals(String.format("ENC-%s-%06d", year, 102), savedSecond.getEncounterNumber());
        assertEquals(EncounterStatus.SCHEDULED, savedFirst.getStatus());
    }

    @Test
    void statusTransitionsAreSaved() {
        Encounter enc = encounter(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(enc));

        service.checkIn(1L);
        assertEquals(EncounterStatus.CHECKED_IN, enc.getStatus());
        service.startEncounter(1L);
        assertEquals(EncounterStatus.IN_PROGRESS, enc.getStatus());
        service.completeEncounter(1L, "Follow up in 3 months");
        assertEquals(EncounterStatus.COMPLETED, enc.getStatus());
        assertEquals("Follow up in 3 months", enc.getNotes());
        service.cancelEncounter(1L);
        assertEquals(EncounterStatus.CANCELLED, enc.getStatus());
        service.markNoShow(1L);
        assertEquals(EncounterStatus.NO_SHOW, enc.getStatus());
    }

    @Test
    void completeWithoutNotesKeepsExistingNotes() {
        Encounter enc = encounter(2L);
        enc.setNotes("existing");
        when(repository.findById(2L)).thenReturn(Optional.of(enc));

        service.completeEncounter(2L, null);

        assertEquals(EncounterStatus.COMPLETED, enc.getStatus());
        assertEquals("existing", enc.getNotes());
    }

    @Test
    void transitionsOnMissingEncounterDoNothing() {
        when(repository.findById(3L)).thenReturn(Optional.empty());

        service.checkIn(3L);
        service.startEncounter(3L);
        service.completeEncounter(3L, "x");
        service.cancelEncounter(3L);
        service.markNoShow(3L);

        verify(repository, never()).save(any());
    }

    @Test
    void scheduleQueriesUseWholeDayWindow() {
        LocalDate day = LocalDate.of(2026, 1, 15);
        ArgumentCaptor<LocalDateTime> start = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> end = ArgumentCaptor.forClass(LocalDateTime.class);
        when(repository.findTodaysSchedule(any(), start.capture(), end.capture())).thenReturn(List.of(encounter(4L)));

        assertEquals(1, service.getProviderSchedule(9L, day).size());
        assertEquals(day.atStartOfDay(), start.getValue());
        assertEquals(day.plusDays(1).atStartOfDay(), end.getValue());
    }

    @Test
    void dateRangeIncludesEndDate() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        service.findByDateRange(from, to);
        verify(repository).findByDateRange(from.atStartOfDay(), LocalDate.of(2026, 2, 1).atStartOfDay());
    }

    @Test
    void lookupsDelegateToRepository() {
        Encounter enc = encounter(5L);
        when(repository.findById(5L)).thenReturn(Optional.of(enc));
        when(repository.findByIdWithDetails(5L)).thenReturn(Optional.of(enc));
        when(repository.findByEncounterNumber("ENC-TEST-5")).thenReturn(Optional.of(enc));
        when(repository.findByPatientId(11L)).thenReturn(List.of(enc));
        Page<Encounter> page = new PageImpl<>(List.of(enc));
        when(repository.findByPatientId(11L, PageRequest.of(0, 10))).thenReturn(page);
        when(repository.findByAttendingProviderId(9L)).thenReturn(List.of(enc));
        when(repository.findByStatus(EncounterStatus.SCHEDULED)).thenReturn(List.of(enc));
        when(repository.countByPatientId(11L)).thenReturn(4L);

        assertSame(enc, service.findById(5L).orElseThrow());
        assertSame(enc, service.findByIdWithDetails(5L).orElseThrow());
        assertSame(enc, service.findByIdForProvider(5L, 9L).orElseThrow());
        assertSame(enc, service.findByEncounterNumber("ENC-TEST-5").orElseThrow());
        assertEquals(List.of(enc), service.findByPatientId(11L));
        assertSame(page, service.findByPatientId(11L, PageRequest.of(0, 10)));
        assertEquals(List.of(enc), service.findByProviderId(9L));
        assertEquals(List.of(enc), service.findByStatus(EncounterStatus.SCHEDULED));
        assertEquals(4L, service.getPatientEncounterCount(11L));
    }

    @Test
    void findByIdForProviderReturnsEmptyWhenMissing() {
        when(repository.findByIdWithDetails(6L)).thenReturn(Optional.empty());
        assertTrue(service.findByIdForProvider(6L, 9L).isEmpty());
    }

    @Test
    void updateSavesEncounter() {
        Encounter enc = encounter(7L);
        enc.setStatus(EncounterStatus.IN_PROGRESS);
        assertSame(enc, service.update(enc));
        assertNotEquals(EncounterStatus.SCHEDULED, enc.getStatus());
        verify(repository).save(enc);
    }
}
