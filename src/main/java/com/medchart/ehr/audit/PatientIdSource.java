package com.medchart.ehr.audit;

/**
 * Where {@link AuditAspect} takes the audited patient id from.
 */
public enum PatientIdSource {
    /** The first {@code Long} argument is the patient id. */
    FIRST_LONG_ARGUMENT,
    /** The returned {@link PatientScoped} value (optionally wrapped in an {@code Optional}) names the patient. */
    RESULT,
    /** The access spans many patients; no single patient id is recorded. */
    NONE
}
