package com.medchart.ehr.audit;

/**
 * A resource that belongs to one patient, so audit events can record the patient
 * even when the resource is looked up by its own id.
 */
public interface PatientScoped {

    Long auditPatientId();
}
