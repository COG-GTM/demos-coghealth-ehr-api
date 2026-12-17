package com.medchart.ehr.util;

public final class PiiMasker {

    private static final String REDACTED = "[redacted]";

    private PiiMasker() {
    }

    public static String maskIdentifier(String value) {
        if (value == null || value.isBlank()) {
            return REDACTED;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "***" + trimmed.substring(trimmed.length() - 4);
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return REDACTED;
        }
        String trimmed = email.trim();
        int atIndex = trimmed.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? trimmed.substring(atIndex) : "");
        }
        return trimmed.charAt(0) + "***" + trimmed.substring(atIndex);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return REDACTED;
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() <= 4) {
            return "****";
        }
        return "***-***-" + digits.substring(digits.length() - 4);
    }
}
