package org.cbioportal.application.file.export.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.ClinicalAttribute;
import org.cbioportal.application.file.model.ClinicalAttributeValue;
import org.cbioportal.application.file.model.ClinicalEvent;
import org.cbioportal.application.file.model.ClinicalEventData;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcClinicalAttributeDataExportRepository implements ClinicalAttributeDataRepository {

  private static final RowMapper<ClinicalAttribute> CLINICAL_ATTR_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalAttribute(
              rs.getString(2), // 2: display_name
              rs.getString(3), // 3: description
              rs.getString(4), // 4: datatype
              rs.getString(5), // 5: priority
              rs.getString(1) // 1: attr_id
              );

  private static final RowMapper<ClinicalAttributeValue> CLINICAL_ATTR_VALUE_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalAttributeValue(
              rs.getLong(1), // 1: rowKey
              rs.getString(2), // 2: attributeId
              rs.getString(3) // 3: attributeValue
              );

  private static final RowMapper<ClinicalEventData> CLINICAL_EVENT_DATA_ROW_MAPPER =
      (rs, rowNum) -> {
        ClinicalEventData ced = new ClinicalEventData();
        ced.setClinicalEventId(getNullableInt(rs, 1)); // 1: clinical_event_id
        ced.setKey(rs.getString(2)); // 2: key
        ced.setValue(rs.getString(3)); // 3: value
        return ced;
      };

  private static final RowMapper<ClinicalEvent> CLINICAL_EVENT_ROW_MAPPER =
      (rs, rowNum) -> {
        ClinicalEvent ce = new ClinicalEvent();
        ce.setClinicalEventId(getNullableInt(rs, 1)); // 1: clinical_event_id
        ce.setPatientId(rs.getString(2)); // 2: patientId
        ce.setStartDate(getNullableInt(rs, 3)); // 3: start_date
        ce.setStopDate(getNullableInt(rs, 4)); // 4: stop_date
        ce.setEventType(rs.getString(5)); // 5: event_type
        return ce;
      };

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private final JdbcClient jdbcClient;

  public JdbcClinicalAttributeDataExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<ClinicalAttribute> getClinicalSampleAttributes(String studyId) {
    String sql =
        """
        SELECT
            cam.attr_id,
            cam.display_name,
            cam.description,
            cam.datatype,
            cam.priority
        FROM clinical_attribute_meta AS cam
        INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cam.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId
          AND cam.patient_attribute = 0
          AND cam.attr_id NOT IN ('MUTATION_COUNT', 'FRACTION_GENOME_ALTERED')
        ORDER BY cam.attr_id ASC
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(CLINICAL_ATTR_ROW_MAPPER).list();
  }

  @Override
  public boolean hasClinicalSampleAttributes(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count() > 0
            FROM sample AS s
            INNER JOIN patient AS p ON p.internal_id = s.patient_id
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id
            WHERE cs.cancer_study_identifier = :studyId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  @Override
  public CloseableIterator<ClinicalAttributeValue> getClinicalSampleAttributeValues(
      String studyId, Set<String> sampleIds) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    String sampleClause = "";
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sampleClause = " AND s.stable_id IN (:sampleIds)";
      params.put("sampleIds", sampleIds);
    }

    String sql =
        "WITH ids_only AS ("
            + "SELECT s.internal_id AS sample_internal_id, s.stable_id AS sampleId, p.stable_id AS patientId "
            + "FROM sample AS s "
            + "INNER JOIN patient AS p ON p.internal_id = s.patient_id "
            + "INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id "
            + "WHERE cs.cancer_study_identifier = :studyId"
            + sampleClause
            + ") SELECT rowKey, attributeId, attributeValue FROM ("
            + "SELECT sample_internal_id AS rowKey, 'PATIENT_ID' AS attributeId, patientId AS attributeValue FROM ids_only "
            + "UNION ALL SELECT sample_internal_id AS rowKey, 'SAMPLE_ID' AS attributeId, sampleId AS attributeValue FROM ids_only "
            + "UNION ALL SELECT ids_only.sample_internal_id AS rowKey, csa.attr_id AS attributeId, csa.attr_value AS attributeValue "
            + "FROM ids_only INNER JOIN clinical_sample AS csa ON csa.internal_id = ids_only.sample_internal_id "
            + "WHERE csa.attr_id NOT IN ('MUTATION_COUNT', 'FRACTION_GENOME_ALTERED')"
            + ") ORDER BY rowKey ASC";

    Stream<ClinicalAttributeValue> stream =
        jdbcClient.sql(sql).params(params).query(CLINICAL_ATTR_VALUE_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public List<ClinicalAttribute> getClinicalPatientAttributes(String studyId) {
    String sql =
        """
        SELECT
            cam.attr_id,
            cam.display_name,
            cam.description,
            cam.datatype,
            cam.priority
        FROM clinical_attribute_meta AS cam
        INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cam.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId
          AND cam.patient_attribute = 1
          AND cam.attr_id NOT IN ('SAMPLE_COUNT')
        ORDER BY cam.attr_id ASC
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(CLINICAL_ATTR_ROW_MAPPER).list();
  }

  @Override
  public boolean hasClinicalPatientAttributes(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count() > 0
            FROM patient AS p
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id
            INNER JOIN clinical_patient AS cpa ON cpa.internal_id = p.internal_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.patient_id = p.internal_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        " WHERE cs.cancer_study_identifier = :studyId AND cpa.attr_id NOT IN ('SAMPLE_COUNT')");
    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  @Override
  public CloseableIterator<ClinicalAttributeValue> getClinicalPatientAttributeValues(
      String studyId, Set<String> sampleIds) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    String sampleJoin = "";
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sampleJoin =
          " INNER JOIN sample AS s ON s.patient_id = p.internal_id AND s.stable_id IN (:sampleIds)";
      params.put("sampleIds", sampleIds);
    }

    String sql =
        "WITH ids_only AS ("
            + "SELECT DISTINCT p.internal_id AS patient_internal_id, p.stable_id AS patientId "
            + "FROM patient AS p"
            + sampleJoin
            + " INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id "
            + "WHERE cs.cancer_study_identifier = :studyId"
            + ") SELECT rowKey, attributeId, attributeValue FROM ("
            + "SELECT patient_internal_id AS rowKey, 'PATIENT_ID' AS attributeId, patientId AS attributeValue FROM ids_only "
            + "UNION ALL SELECT ids_only.patient_internal_id AS rowKey, cpa.attr_id AS attributeId, cpa.attr_value AS attributeValue "
            + "FROM ids_only INNER JOIN clinical_patient AS cpa ON cpa.internal_id = ids_only.patient_internal_id "
            + "WHERE cpa.attr_id NOT IN ('SAMPLE_COUNT')"
            + ") ORDER BY rowKey ASC";

    Stream<ClinicalAttributeValue> stream =
        jdbcClient.sql(sql).params(params).query(CLINICAL_ATTR_VALUE_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public boolean hasClinicalTimelineData(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count() > 0
            FROM clinical_event_derived AS ce_derived
            INNER JOIN patient AS p ON p.internal_id = ce_derived.patient_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.patient_id = p.internal_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        " INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id "
            + "WHERE cs.cancer_study_identifier = :studyId");
    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  @Override
  public List<String> getDistinctClinicalEventKeys(String studyId, String eventType) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT DISTINCT ce_data.`key`
            FROM clinical_event_derived AS ce_derived
            INNER JOIN clinical_event_data AS ce_data
                ON ce_data.clinical_event_id = ce_derived.clinical_event_id
            INNER JOIN patient AS p ON p.internal_id = ce_derived.patient_id
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id
            WHERE cs.cancer_study_identifier = :studyId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (eventType != null && !eventType.isBlank()) {
      sql.append(" AND ce_derived.event_type = :eventType");
      params.put("eventType", eventType);
    }
    sql.append(" ORDER BY ce_data.`key` ASC");
    return jdbcClient.sql(sql.toString()).params(params).query(STRING_ROW_MAPPER).list();
  }

  @Override
  public CloseableIterator<ClinicalEventData> getClinicalEventData(
      String studyId, String eventType, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT DISTINCT
                ce_data.clinical_event_id,
                ce_data.`key`,
                ce_data.value
            FROM clinical_event_derived AS ce_derived
            INNER JOIN clinical_event_data AS ce_data
                ON ce_data.clinical_event_id = ce_derived.clinical_event_id
            INNER JOIN patient AS p ON p.internal_id = ce_derived.patient_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.patient_id = p.internal_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        " INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id "
            + "WHERE cs.cancer_study_identifier = :studyId");
    if (eventType != null && !eventType.isBlank()) {
      sql.append(" AND ce_derived.event_type = :eventType");
      params.put("eventType", eventType);
    }
    sql.append(" ORDER BY ce_data.clinical_event_id ASC");

    Stream<ClinicalEventData> stream =
        jdbcClient
            .sql(sql.toString())
            .params(params)
            .query(CLINICAL_EVENT_DATA_ROW_MAPPER)
            .stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public CloseableIterator<ClinicalEvent> getClinicalEvents(
      String studyId, String eventType, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT DISTINCT
                ce_derived.clinical_event_id,
                p.stable_id,
                ce_derived.start_date,
                ce_derived.stop_date,
                ce_derived.event_type
            FROM clinical_event_derived AS ce_derived
            INNER JOIN patient AS p ON p.internal_id = ce_derived.patient_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.patient_id = p.internal_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        " INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id "
            + "WHERE cs.cancer_study_identifier = :studyId");
    if (eventType != null && !eventType.isBlank()) {
      sql.append(" AND ce_derived.event_type = :eventType");
      params.put("eventType", eventType);
    }
    sql.append(" ORDER BY ce_derived.clinical_event_id ASC");

    Stream<ClinicalEvent> stream =
        jdbcClient.sql(sql.toString()).params(params).query(CLINICAL_EVENT_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public List<String> getDistinctEventTypes(String studyId) {
    String sql =
        """
        SELECT DISTINCT ce_derived.event_type
        FROM clinical_event_derived AS ce_derived
        INNER JOIN patient AS p ON p.internal_id = ce_derived.patient_id
        INNER JOIN cancer_study AS cs ON cs.cancer_study_id = p.cancer_study_id
        WHERE cs.cancer_study_identifier = :studyId
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(STRING_ROW_MAPPER).list();
  }

  private static Integer getNullableInt(ResultSet rs, int idx) throws SQLException {
    int val = rs.getInt(idx);
    return rs.wasNull() ? null : val;
  }
}
