package com.medchart.ehr.service.chronic;

import com.medchart.ehr.audit.PatientAccessLogger;
import com.medchart.ehr.service.ProviderNotificationService;
import com.medchart.ehr.service.ProviderNotificationService.NotificationResult;
import com.medchart.ehr.service.ProviderNotificationService.NotificationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class MedicationNotificationServiceTest {

    private ProviderNotificationService providerNotificationService;
    private MedicationNotificationService service;

    @BeforeEach
    void setUp() {
        providerNotificationService = spy(new ProviderNotificationService());
        service = new MedicationNotificationService(providerNotificationService, mock(PatientAccessLogger.class));
    }

    @Test
    void nonAdherenceAlertSendsInAppNotificationWithPdcPercent() {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> metadata = ArgumentCaptor.forClass(Map.class);

        service.sendNonAdherenceAlert(5L, 11L, "MRN-TEST-1", "Test Patient", "Metformin", 0.65).join();

        verify(providerNotificationService).notifyProvider(eq(5L), isNull(), isNull(), eq(NotificationType.IN_APP),
                eq("Medication Non-Adherence Alert: Test Patient"), message.capture(), metadata.capture());
        assertTrue(message.getValue().contains(String.format("PDC score of %.1f%% for Metformin", 65.0)));
        assertEquals("NON_ADHERENCE", metadata.getValue().get("alertType"));
        assertEquals(0.65, metadata.getValue().get("pdcScore"));
    }

    @Test
    void careGapAlertIncludesGapDescription() {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> metadata = ArgumentCaptor.forClass(Map.class);

        service.sendCareGapAlert(5L, 11L, "MRN-TEST-1", "Test Patient", "EYE_EXAM", "Annual eye exam overdue").join();

        verify(providerNotificationService).notifyProvider(eq(5L), isNull(), isNull(), eq(NotificationType.IN_APP),
                eq("Care Gap Alert: Test Patient - EYE_EXAM"), message.capture(), metadata.capture());
        assertTrue(message.getValue().contains("Annual eye exam overdue"));
        assertEquals("CARE_GAP", metadata.getValue().get("alertType"));
        assertEquals("EYE_EXAM", metadata.getValue().get("gapType"));
    }

    @Test
    void criticalLabAlertEscalatesAsHighSeverity() {
        service.sendCriticalLabAlert(5L, 11L, "MRN-TEST-1", "Test Patient", "HbA1c", "10.4", "9.0").join();

        verify(providerNotificationService).sendCriticalAlert(5L, 11L, "MRN-TEST-1", "CRITICAL_LAB",
                "HbA1c result 10.4 exceeds critical threshold 9.0", "HIGH");
    }

    @Test
    void refillReminderCompletesWithoutNotifyingProvider() {
        CompletableFuture<Void> result = service.sendRefillReminder(11L, "MRN-TEST-1", "555-0100", "Metformin",
                LocalDate.now().plusDays(3));
        assertNull(result.join());
        verifyNoInteractions(providerNotificationService);
    }

    @Test
    void dailyDigestSkippedWhenNothingToReport() {
        assertNull(service.sendDailyDigest(5L, "provider@example.test", 0, 0, 0).join());
        verifyNoInteractions(providerNotificationService);
    }

    @Test
    void dailyDigestEmailsSummaryOfAllItems() {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);

        service.sendDailyDigest(5L, "provider@example.test", 2, 3, 1).join();

        verify(providerNotificationService).notifyProvider(eq(5L), eq("provider@example.test"), isNull(),
                eq(NotificationType.EMAIL), eq("Daily Chronic Care Digest: 6 items need attention"),
                message.capture(), any());
        assertTrue(message.getValue().contains("- 2 patients with medication adherence issues"));
        assertTrue(message.getValue().contains("- 3 care gaps identified"));
        assertTrue(message.getValue().contains("- 1 critical lab results"));
    }

    @Test
    void providerNotificationReportsSuccessForEveryChannel() {
        for (NotificationType type : NotificationType.values()) {
            NotificationResult result = providerNotificationService.notifyProvider(5L, "provider@example.test",
                    "555-0100", type, "subject", "body", Map.of()).join();
            assertTrue(result.isSuccess());
            assertEquals(type, result.getType());
            assertEquals(5L, result.getProviderId());
        }
        assertTrue(providerNotificationService.notifyCareTeam(11L, java.util.List.of(1L, 2L), "s", "m").join().isEmpty());
        verify(providerNotificationService, org.mockito.Mockito.atLeastOnce())
                .notifyProvider(any(), anyString(), anyString(), any(), anyString(), anyString(), any());
    }
}
