package org.cbioportal.application.rest.vcolumnstore;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.ClinicalDataMapper;
import org.cbioportal.application.rest.response.ClinicalDataDTO;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ColumnStoreRemainingLegacyController {

  private final JdbcClient jdbcClient;
  private final ClinicalDataRepository clinicalDataRepository;

  public ColumnStoreRemainingLegacyController(
      JdbcClient jdbcClient, ClinicalDataRepository clinicalDataRepository) {
    this.jdbcClient = jdbcClient;
    this.clinicalDataRepository = clinicalDataRepository;
  }

  public record PatientDTO(
      String patientId,
      String studyId,
      Object cancerStudy,
      Object study,
      String uniquePatientKey,
      String uniqueSampleKey) {
    public PatientDTO(String patientId, String studyId) {
      this(patientId, studyId, null, null, patientId, patientId);
    }
  }

  @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity health() {
    return ResponseEntity.ok(Map.of("status", "UP"));
  }

  @GetMapping(value = "/patients", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<PatientDTO>> getAllPatientsSimple(
      @RequestParam(defaultValue = "0") int pageNumber,
      @RequestParam(defaultValue = "10000") int pageSize) {
    String sql =
        """
        SELECT
            p.stable_id AS patient_id,
            cs.cancer_study_identifier AS study_id
        FROM patient p
        INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
        LIMIT :limit OFFSET :offset
        """;
    try {
      List<PatientDTO> list =
          jdbcClient
              .sql(sql)
              .param("limit", pageSize)
              .param("offset", pageNumber * pageSize)
              .query(
                  (rs, rowNum) ->
                      new PatientDTO(rs.getString("patient_id"), rs.getString("study_id")))
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  public record PatientIdentifier(String patientId, String studyId) {}

  public record PatientFilter(List<PatientIdentifier> patientIdentifiers, List<String> studyIds) {}

  @PostMapping(
      value = "/patients/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<PatientDTO>> fetchPatients(
      @RequestBody(required = false) PatientFilter filter) {
    if (filter == null) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    if (filter.studyIds() != null && !filter.studyIds().isEmpty()) {
      String sql =
          """
          SELECT
              p.stable_id AS patient_id,
              cs.cancer_study_identifier AS study_id
          FROM patient p
          INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
          WHERE cs.cancer_study_identifier IN (:studyIds)
          """;
      List<PatientDTO> list =
          jdbcClient
              .sql(sql)
              .param("studyIds", filter.studyIds())
              .query(
                  (rs, rowNum) ->
                      new PatientDTO(rs.getString("patient_id"), rs.getString("study_id")))
              .list();
      return ResponseEntity.ok(list);
    }
    if (filter.patientIdentifiers() != null && !filter.patientIdentifiers().isEmpty()) {
      List<String> studyIds =
          filter.patientIdentifiers().stream().map(PatientIdentifier::studyId).distinct().toList();
      List<String> patientIds =
          filter.patientIdentifiers().stream()
              .map(PatientIdentifier::patientId)
              .distinct()
              .toList();
      String sql =
          """
          SELECT
              p.stable_id AS patient_id,
              cs.cancer_study_identifier AS study_id
          FROM patient p
          INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
          WHERE cs.cancer_study_identifier IN (:studyIds) AND p.stable_id IN (:patientIds)
          """;
      List<PatientDTO> list =
          jdbcClient
              .sql(sql)
              .param("studyIds", studyIds)
              .param("patientIds", patientIds)
              .query(
                  (rs, rowNum) ->
                      new PatientDTO(rs.getString("patient_id"), rs.getString("study_id")))
              .list();
      return ResponseEntity.ok(list);
    }
    return ResponseEntity.ok(Collections.emptyList());
  }

  @GetMapping(value = "/studies/{studyId}/patients", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<PatientDTO>> getPatientsByStudy(@PathVariable String studyId) {
    String sql =
        """
        SELECT
            p.stable_id AS patient_id,
            cs.cancer_study_identifier AS study_id
        FROM patient p
        INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId
        """;
    try {
      List<PatientDTO> list =
          jdbcClient
              .sql(sql)
              .param("studyId", studyId)
              .query(
                  (rs, rowNum) ->
                      new PatientDTO(rs.getString("patient_id"), rs.getString("study_id")))
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(
      value = "/studies/{studyId}/patients/{patientId}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<PatientDTO> getPatientById(
      @PathVariable String studyId, @PathVariable String patientId) {
    String sql =
        """
        SELECT
            p.stable_id AS patient_id,
            cs.cancer_study_identifier AS study_id
        FROM patient p
        INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId AND p.stable_id = :patientId
        LIMIT 1
        """;
    try {
      return jdbcClient
          .sql(sql)
          .param("studyId", studyId)
          .param("patientId", patientId)
          .query(
              (rs, rowNum) -> new PatientDTO(rs.getString("patient_id"), rs.getString("study_id")))
          .optional()
          .map(ResponseEntity::ok)
          .orElseGet(() -> ResponseEntity.notFound().build());
    } catch (Exception e) {
      return ResponseEntity.notFound().build();
    }
  }

  @GetMapping(
      value = "/studies/{studyId}/patients/{patientId}/clinical-data",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<ClinicalDataDTO>> getPatientClinicalData(
      @PathVariable String studyId, @PathVariable String patientId) {
    List<ClinicalDataDTO> list =
        clinicalDataRepository
            .fetchClinicalDataSummary(
                List.of(studyId + "_" + patientId),
                null,
                List.of(studyId),
                ClinicalDataType.PATIENT)
            .stream()
            .map(ClinicalDataMapper.INSTANCE::toClinicalDataDTO)
            .toList();
    return ResponseEntity.ok(list);
  }

  @GetMapping(
      value = "/studies/{studyId}/samples/{sampleId}/clinical-data",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<ClinicalDataDTO>> getSampleClinicalData(
      @PathVariable String studyId, @PathVariable String sampleId) {
    List<ClinicalDataDTO> list =
        clinicalDataRepository
            .fetchClinicalDataSummary(
                List.of(studyId + "_" + sampleId), null, List.of(studyId), ClinicalDataType.SAMPLE)
            .stream()
            .map(ClinicalDataMapper.INSTANCE::toClinicalDataDTO)
            .toList();
    return ResponseEntity.ok(list);
  }
}
