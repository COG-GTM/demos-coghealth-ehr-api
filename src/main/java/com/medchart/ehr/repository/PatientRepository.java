package com.medchart.ehr.repository;

import com.medchart.ehr.domain.patient.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PatientRepository extends JpaRepository<Patient, Long> {

    Optional<Patient> findByMrn(String mrn);

    Optional<Patient> findBySsn(String ssn);

    Page<Patient> findByLastNameContainingIgnoreCase(String lastName, Pageable pageable);

    @Query("SELECT p FROM Patient p WHERE " +
           "LOWER(p.lastName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
           "LOWER(p.firstName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
           "p.mrn LIKE CONCAT('%', :searchTerm, '%')")
    Page<Patient> searchPatients(String searchTerm, Pageable pageable);

    String CARE_RELATIONSHIP = "(p.primary_provider_id = :providerId OR EXISTS (SELECT 1 FROM encounters e " +
            "WHERE e.patient_id = p.id AND (e.attending_provider_id = :providerId OR e.provider_id = :providerId)))";

    String SEARCH_TERM = "(LOWER(p.last_name) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(p.first_name) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR p.mrn LIKE CONCAT('%', :searchTerm, '%'))";

    @Query(value = "SELECT COUNT(*) FROM patients p WHERE p.id = :patientId AND " + CARE_RELATIONSHIP,
           nativeQuery = true)
    long countCareRelationships(@Param("patientId") Long patientId, @Param("providerId") Long providerId);

    @Query(value = "SELECT p.* FROM patients p WHERE " + SEARCH_TERM + " AND " + CARE_RELATIONSHIP + " ORDER BY p.id",
           countQuery = "SELECT COUNT(*) FROM patients p WHERE " + SEARCH_TERM + " AND " + CARE_RELATIONSHIP,
           nativeQuery = true)
    Page<Patient> searchPatientsForProvider(@Param("searchTerm") String searchTerm,
                                            @Param("providerId") Long providerId,
                                            Pageable pageable);

    List<Patient> findByDateOfBirth(LocalDate dateOfBirth);

    @Query("SELECT p FROM Patient p WHERE p.lastName = :lastName AND p.dateOfBirth = :dob")
    List<Patient> findByLastNameAndDob(String lastName, LocalDate dob);

    List<Patient> findByActiveTrue();

    @Query("SELECT COUNT(p) FROM Patient p WHERE p.active = true")
    long countActivePatients();
}
