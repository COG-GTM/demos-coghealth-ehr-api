package com.medchart.ehr.service.chronic;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PharmacyIntegrationServiceTest {

    private final PharmacyIntegrationService service = new PharmacyIntegrationService();

    @Test
    void sendPrescriptionIsNotYetImplemented() {
        PharmacyIntegrationService.PrescriptionData data = new PharmacyIntegrationService.PrescriptionData();
        data.setDrugName("Metformin");
        data.setQuantity(60);
        assertThrows(UnsupportedOperationException.class,
                () -> service.sendPrescription(1L, "MRN-TEST-1", "1234567", data));
    }

    @Test
    void checkFormularyIsNotYetImplemented() {
        assertThrows(UnsupportedOperationException.class,
                () -> service.checkFormulary("MRN-TEST-1", "PAYER-1", "00000-0000-00", 30));
    }

    @Test
    void getMedicationHistoryIsNotYetImplemented() {
        assertThrows(UnsupportedOperationException.class,
                () -> service.getMedicationHistory("MRN-TEST-1", LocalDate.now().minusMonths(6), LocalDate.now()));
    }

    @Test
    void requestRefillIsNotYetImplemented() {
        assertThrows(UnsupportedOperationException.class, () -> service.requestRefill(1L, "1234567", 30, 30));
    }

    @Test
    void cancelPrescriptionIsNotYetImplemented() {
        UnsupportedOperationException ex = assertThrows(UnsupportedOperationException.class,
                () -> service.cancelPrescription(1L, "1234567", "Duplicate"));
        assertTrue(ex.getMessage().startsWith("Not yet implemented"));
    }

    @Test
    void prescriptionDataHoldsValues() {
        PharmacyIntegrationService.PrescriptionData data = new PharmacyIntegrationService.PrescriptionData();
        data.setNdc("00000-0000-00");
        data.setDaysSupply(30);
        data.setRefills(2);
        data.setDaw(true);
        assertEquals("00000-0000-00", data.getNdc());
        assertEquals(30, data.getDaysSupply());
        assertEquals(2, data.getRefills());
        assertTrue(data.isDaw());
    }
}
