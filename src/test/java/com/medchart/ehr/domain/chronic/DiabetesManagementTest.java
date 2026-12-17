package com.medchart.ehr.domain.chronic;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiabetesManagementTest {

    private DiabetesManagement withHba1c(String value) {
        DiabetesManagement dm = new DiabetesManagement();
        dm.setLastHba1cValue(value == null ? null : new BigDecimal(value));
        return dm;
    }

    @Test
    void controlStatusUnknownWithoutHba1c() {
        DiabetesManagement dm = withHba1c(null);
        dm.onCreate();
        assertEquals(DiabetesManagement.ControlStatus.UNKNOWN, dm.getHba1cControlStatus());
        assertNotNull(dm.getCreatedAt());
        assertNotNull(dm.getUpdatedAt());
    }

    @Test
    void controlStatusControlledAtOrBelowSeven() {
        DiabetesManagement dm = withHba1c("7.0");
        dm.onCreate();
        assertEquals(DiabetesManagement.ControlStatus.CONTROLLED, dm.getHba1cControlStatus());
    }

    @Test
    void controlStatusSuboptimalBetweenSevenAndNine() {
        DiabetesManagement dm = withHba1c("9.0");
        dm.onCreate();
        assertEquals(DiabetesManagement.ControlStatus.SUBOPTIMAL, dm.getHba1cControlStatus());
    }

    @Test
    void controlStatusRecalculatedOnUpdate() {
        DiabetesManagement dm = withHba1c("6.5");
        dm.onCreate();
        dm.setLastHba1cValue(new BigDecimal("10.2"));
        dm.onUpdate();
        assertEquals(DiabetesManagement.ControlStatus.UNCONTROLLED, dm.getHba1cControlStatus());
    }

    @Test
    void examsOverdueWhenNeverPerformed() {
        DiabetesManagement dm = new DiabetesManagement();
        assertTrue(dm.isEyeExamOverdue());
        assertTrue(dm.isFootExamOverdue());
        assertTrue(dm.isNephropathyScreenOverdue());
    }

    @Test
    void examsNotOverdueWhenRecent() {
        DiabetesManagement dm = new DiabetesManagement();
        LocalDate lastMonth = LocalDate.now().minusMonths(1);
        dm.setLastEyeExamDate(lastMonth);
        dm.setLastFootExamDate(lastMonth);
        dm.setLastNephropathyScreenDate(lastMonth);
        assertFalse(dm.isEyeExamOverdue());
        assertFalse(dm.isFootExamOverdue());
        assertFalse(dm.isNephropathyScreenOverdue());
    }

    @Test
    void examsOverdueAfterTheirIntervals() {
        DiabetesManagement dm = new DiabetesManagement();
        dm.setLastEyeExamDate(LocalDate.now().minusYears(1).minusDays(1));
        dm.setLastFootExamDate(LocalDate.now().minusMonths(3).minusDays(1));
        dm.setLastNephropathyScreenDate(LocalDate.now().minusYears(2));
        assertTrue(dm.isEyeExamOverdue());
        assertTrue(dm.isFootExamOverdue());
        assertTrue(dm.isNephropathyScreenOverdue());
    }
}
