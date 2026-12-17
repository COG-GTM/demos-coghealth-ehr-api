package com.medchart.ehr.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PiiMaskerTest {

    @Test
    void maskIdentifierMasksAllButLastFour() {
        assertEquals("***6789", PiiMasker.maskIdentifier("MRN123456789"));
        assertEquals("****", PiiMasker.maskIdentifier("1234"));
        assertEquals("[redacted]", PiiMasker.maskIdentifier(null));
        assertEquals("[redacted]", PiiMasker.maskIdentifier("   "));
    }

    @Test
    void maskEmailPreservesFirstCharAndDomain() {
        assertEquals("a***@hospital.org", PiiMasker.maskEmail("alice@hospital.org"));
        assertEquals("***@hospital.org", PiiMasker.maskEmail("a@hospital.org"));
        assertEquals("***", PiiMasker.maskEmail("invalid"));
        assertEquals("[redacted]", PiiMasker.maskEmail(null));
    }

    @Test
    void maskPhonePreservesLastFourDigits() {
        assertEquals("***-***-4567", PiiMasker.maskPhone("(555) 123-4567"));
        assertEquals("****", PiiMasker.maskPhone("1234"));
        assertEquals("[redacted]", PiiMasker.maskPhone(""));
    }
}
