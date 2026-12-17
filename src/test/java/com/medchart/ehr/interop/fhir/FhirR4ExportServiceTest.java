package com.medchart.ehr.interop.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medchart.ehr.legacy.DepartmentMapping;
import com.medchart.ehr.legacy.HrPtoRecord;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FhirR4ExportServiceTest {

    private final FhirR4ExportService service = new FhirR4ExportService();
    private final DepartmentMapping mapping = new DepartmentMapping();
    private final ObjectMapper json = new ObjectMapper();

    static HrPtoRecord record(String id, String last, String first, String npi, String costCenter,
                              String ptoStart, String ptoEnd) {
        HrPtoRecord r = new HrPtoRecord();
        r.employeeId = id;
        r.lastName = last;
        r.firstName = first;
        r.npi = npi;
        r.costCenter = costCenter;
        r.ptoStart = ptoStart;
        r.ptoEnd = ptoEnd;
        r.ptoType = "Vacation";
        r.status = "Approved";
        r.notes = "";
        return r;
    }

    private JsonNode find(List<ExportedResource> resources, String type) throws Exception {
        for (ExportedResource r : resources) {
            if (r.getResourceType().equals(type)) {
                return json.readTree(r.getJson());
            }
        }
        throw new AssertionError("No " + type + " resource");
    }

    @Test
    void matchedRecordIsEnrichedWithNpiSystemDepartmentAndOffsetInstants() throws Exception {
        List<ExportedResource> resources = service.export(
                List.of(record("T001", "Sample", "Ana", "0000000001", "CC-200-5410", "2026-10-14", "2026-10-15")),
                mapping, "20261001");

        assertEquals(List.of("Practitioner", "PractitionerRole", "Schedule", "Slot"),
                resources.stream().map(ExportedResource::getResourceType).collect(Collectors.toList()));

        JsonNode practitioner = find(resources, "Practitioner");
        assertEquals("T001", practitioner.path("id").asText());
        assertEquals(FhirR4ExportService.NPI_SYSTEM, practitioner.path("identifier").get(1).path("system").asText());
        assertEquals("0000000001", practitioner.path("identifier").get(1).path("value").asText());
        assertEquals("Sample", practitioner.path("name").get(0).path("family").asText());

        JsonNode role = find(resources, "PractitionerRole");
        assertEquals(FhirR4ExportService.ORGANIZATION_PREFIX + "2130", role.path("organization").path("reference").asText());
        assertEquals("Main OR - Tower", role.path("organization").path("display").asText());

        JsonNode schedule = find(resources, "Schedule");
        assertEquals("PractitionerRole/T001", schedule.path("actor").get(0).path("reference").asText());
        assertEquals("OR block schedule Sample, Ana (CC-200-5410)", schedule.path("comment").asText());

        JsonNode slot = find(resources, "Slot");
        assertEquals("T001-pto", slot.path("id").asText());
        assertEquals("Schedule/T001", slot.path("schedule").path("reference").asText());
        assertEquals("busy-unavailable", slot.path("status").asText());
        assertEquals("2026-10-14T00:00:00-04:00", slot.path("start").asText());
        assertEquals("2026-10-15T23:59:59-04:00", slot.path("end").asText());
        assertEquals("Vacation", slot.path("comment").asText());
    }

    @Test
    void unmatchedRecordIsPassedThroughWithoutEnrichment() throws Exception {
        List<ExportedResource> resources = service.export(
                List.of(record("T002", "Sample", "Bo", "0000000002", "CC-999-0000", "2026-10-20", "")),
                mapping, "20261001");

        JsonNode practitioner = find(resources, "Practitioner");
        assertFalse(practitioner.path("identifier").get(1).has("system"));
        assertFalse(find(resources, "PractitionerRole").has("organization"));
        assertFalse(find(resources, "Schedule").has("actor"));

        JsonNode slot = find(resources, "Slot");
        assertEquals("2026-10-20T00:00:00", slot.path("start").asText());
        assertEquals("2026-10-20T23:59:59", slot.path("end").asText());
    }

    @Test
    void unmatchedFreeTextPeriodIsKeptVerbatim() throws Exception {
        List<ExportedResource> resources = service.export(
                List.of(record("T003", "Sample", "Cy", "", "CC-999-0000", "next week", "")),
                mapping, "20261001");

        assertEquals(1, find(resources, "Practitioner").path("identifier").size());
        JsonNode slot = find(resources, "Slot");
        assertEquals("next week", slot.path("start").asText());
        assertEquals("next week", slot.path("end").asText());
    }

    @Test
    void recordWithoutPtoProducesNoSlot() {
        List<ExportedResource> resources = service.export(
                List.of(record("T004", "Sample", "Di", null, "CC-200-5412", "", "")),
                mapping, "20261001");

        assertEquals(3, resources.size());
        assertTrue(resources.stream().noneMatch(r -> r.getResourceType().equals("Slot")));
        assertEquals("Practitioner/T004", resources.get(0).getReference());
        assertEquals("T004", resources.get(0).getSourceEmployeeId());
    }
}
