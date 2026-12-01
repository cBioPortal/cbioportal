package org.cbioportal.application.rest.vcolumnstore;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.ClinicalDataMapper;
import org.cbioportal.application.rest.mapper.ClinicalEventMapper;
import org.cbioportal.application.rest.response.ClinicalDataDTO;
import org.cbioportal.application.rest.response.ClinicalEventDTO;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.clinical.repository.ClinicalEventRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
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
  private final ClinicalEventRepository clinicalEventRepository;

  public ColumnStoreRemainingLegacyController(
      JdbcClient jdbcClient,
      ClinicalDataRepository clinicalDataRepository,
      ClinicalEventRepository clinicalEventRepository) {
    this.jdbcClient = jdbcClient;
    this.clinicalDataRepository = clinicalDataRepository;
    this.clinicalEventRepository = clinicalEventRepository;
  }

  @com.fasterxml.jackson.annotation.JsonInclude(
      com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  public record PatientDTO(
      String patientId,
      String studyId,
      Object cancerStudy,
      Object study,
      String uniquePatientKey,
      String uniqueSampleKey) {
    public PatientDTO(String patientId, String studyId) {
      this(
          patientId,
          studyId,
          null,
          null,
          org.cbioportal.domain.common.StudyTokenUtils.calculateBase64(patientId, studyId),
          null);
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
      @PathVariable String studyId,
      @PathVariable String patientId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    List<String> ids = List.of(studyId + "_" + patientId);
    var rows =
        switch (projection) {
          case DETAILED ->
              clinicalDataRepository.fetchClinicalDataDetailed(
                  ids, null, List.of(studyId), ClinicalDataType.PATIENT);
          case ID ->
              clinicalDataRepository.fetchClinicalDataId(
                  ids, null, List.of(studyId), ClinicalDataType.PATIENT);
          default ->
              clinicalDataRepository.fetchClinicalDataSummary(
                  ids, null, List.of(studyId), ClinicalDataType.PATIENT);
        };
    return ResponseEntity.ok(
        rows.stream().map(ClinicalDataMapper.INSTANCE::toClinicalDataDTO).toList());
  }

  @GetMapping(
      value = "/studies/{studyId}/samples/{sampleId}/clinical-data",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<ClinicalDataDTO>> getSampleClinicalData(
      @PathVariable String studyId,
      @PathVariable String sampleId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    List<String> ids = List.of(studyId + "_" + sampleId);
    var rows =
        switch (projection) {
          case DETAILED ->
              clinicalDataRepository.fetchClinicalDataDetailed(
                  ids, null, List.of(studyId), ClinicalDataType.SAMPLE);
          case ID ->
              clinicalDataRepository.fetchClinicalDataId(
                  ids, null, List.of(studyId), ClinicalDataType.SAMPLE);
          default ->
              clinicalDataRepository.fetchClinicalDataSummary(
                  ids, null, List.of(studyId), ClinicalDataType.SAMPLE);
        };
    return ResponseEntity.ok(
        rows.stream().map(ClinicalDataMapper.INSTANCE::toClinicalDataDTO).toList());
  }

  @GetMapping(
      value = "/studies/{studyId}/patients/{patientId}/clinical-events",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(
      "hasPermission(#studyId, 'CancerStudyId', T(org.cbioportal.domain.security.AccessLevel).READ)")
  public ResponseEntity<List<ClinicalEventDTO>> getPatientClinicalEvents(
      @PathVariable String studyId,
      @PathVariable String patientId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @RequestParam(defaultValue = "10000000") int pageSize,
      @RequestParam(defaultValue = "0") int pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    List<ClinicalEventDTO> events =
        ClinicalEventMapper.INSTANCE.toDtos(
            clinicalEventRepository.getPatientClinicalEvents(
                studyId, patientId, projection, pageSize, pageNumber, sortBy, direction));
    return ResponseEntity.ok(events);
  }

  @GetMapping(
      value = "/studies/{studyId}/significantly-mutated-genes",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(
      "hasPermission(#studyId, 'CancerStudyId', T(org.cbioportal.domain.security.AccessLevel).READ)")
  public ResponseEntity<List<Map<String, Object>>> getSignificantlyMutatedGenes(
      @PathVariable String studyId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @RequestParam(defaultValue = "10000000") int pageSize,
      @RequestParam(defaultValue = "0") int pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    String sql =
        """
        SELECT
            m.entrez_gene_id,
            m.rank,
            m.num_mutated_cases,
            m.p_value,
            m.q_value
        FROM mutsig m
        INNER JOIN cancer_study cs ON m.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId
        ORDER BY m.rank ASC
        LIMIT :limit OFFSET :offset
        """;
    try {
      List<Map<String, Object>> list =
          jdbcClient
              .sql(sql)
              .param("studyId", studyId)
              .param("limit", pageSize)
              .param("offset", pageNumber * pageSize)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("studyId", studyId);
                    m.put("entrezGeneId", rs.getInt("entrez_gene_id"));
                    m.put("rank", rs.getInt("rank"));
                    m.put("numberOfMutatedSamples", rs.getInt("num_mutated_cases"));
                    m.put("pValue", rs.getDouble("p_value"));
                    m.put("qValue", rs.getDouble("q_value"));
                    return m;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }
}
