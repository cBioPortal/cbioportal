package org.cbioportal.application.rest.vcolumnstore;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ColumnStoreTreatmentController {

  private final JdbcClient jdbcClient;

  public ColumnStoreTreatmentController(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public record TreatmentDTO(
      String studyId,
      String patientId,
      String sampleId,
      String treatmentType,
      String agent,
      String startDate,
      String endDate) {}

  @PostMapping(
      value = "/treatments/patient",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List> fetchPatientTreatments(
      @RequestBody(required = false) Object request) {
    String sql =
        """
        SELECT
            study_id,
            patient_id,
            treatment_type,
            agent,
            start_date,
            end_date
        FROM treatment
        LIMIT 1000
        """;
    try {
      List list =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("studyId", rs.getString("study_id"));
                    map.put("patientId", rs.getString("patient_id"));
                    map.put("treatmentType", rs.getString("treatment_type"));
                    map.put("agent", rs.getString("agent"));
                    map.put("startDate", rs.getString("start_date"));
                    map.put("endDate", rs.getString("end_date"));
                    return map;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/treatments/sample",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List> fetchSampleTreatments(@RequestBody(required = false) Object request) {
    String sql =
        """
        SELECT
            study_id,
            patient_id,
            sample_id,
            treatment_type,
            agent,
            start_date,
            end_date
        FROM treatment
        LIMIT 1000
        """;
    try {
      List list =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("studyId", rs.getString("study_id"));
                    map.put("patientId", rs.getString("patient_id"));
                    map.put("sampleId", rs.getString("sample_id"));
                    map.put("treatmentType", rs.getString("treatment_type"));
                    map.put("agent", rs.getString("agent"));
                    map.put("startDate", rs.getString("start_date"));
                    map.put("endDate", rs.getString("end_date"));
                    return map;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/treatments/display-patient",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Boolean> displayPatientTreatments(
      @RequestBody(required = false) List<String> studyIds) {
    return ResponseEntity.ok(hasTreatments(studyIds));
  }

  @PostMapping(
      value = "/treatments/display-sample",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Boolean> displaySampleTreatments(
      @RequestBody(required = false) List<String> studyIds) {
    return ResponseEntity.ok(hasTreatments(studyIds));
  }

  private boolean hasTreatments(List<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return false;
    }
    String sql =
        """
        SELECT COUNT(*) > 0
        FROM clinical_event_data_derived
        WHERE cancer_study_identifier IN (:studyIds)
          AND lower(event_type) = 'treatment'
          AND key = 'AGENT'
        LIMIT 1
        """;
    return Boolean.TRUE.equals(
        jdbcClient.sql(sql).param("studyIds", studyIds).query(Boolean.class).single());
  }
}
