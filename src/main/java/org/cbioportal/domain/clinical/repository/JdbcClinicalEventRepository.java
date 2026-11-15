package org.cbioportal.domain.clinical.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.clinical.ClinicalEvent;
import org.cbioportal.domain.clinical.ClinicalEventData;
import org.cbioportal.domain.clinical.ClinicalEventTypeCount;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcClinicalEventRepository implements ClinicalEventRepository {

  private static final RowMapper<ClinicalEventTypeCount> EVENT_TYPE_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalEventTypeCount(
              rs.getString(1), // 1: event_type
              rs.getInt(2) // 2: count(DISTINCT patient_unique_id)
              );

  private static final RowMapper<ClinicalEvent> ID_EVENT_ROW_MAPPER =
      (rs, rowNum) ->
          ClinicalEvent.idOnly(
              rs.getInt(1), // 1: clinical_event_id
              rs.getString(2), // 2: event_type
              rs.getString(3), // 3: patient.stable_id
              rs.getString(4) // 4: cancer_study.cancer_study_identifier
              );

  private static final RowMapper<ClinicalEvent> SUMMARY_EVENT_ROW_MAPPER =
      (rs, rowNum) -> {
        int rawStart = rs.getInt(5); // 5: start_date
        Integer startDate = rs.wasNull() ? null : rawStart;
        int rawStop = rs.getInt(6); // 6: stop_date
        Integer stopDate = rs.wasNull() ? null : rawStop;
        return ClinicalEvent.summary(
            rs.getInt(1), // 1: clinical_event_id
            rs.getString(2), // 2: event_type
            rs.getString(3), // 3: patient.stable_id
            rs.getString(4), // 4: cancer_study.cancer_study_identifier
            startDate,
            stopDate);
      };

  private static final RowMapper<ClinicalEventData> EVENT_DATA_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalEventData(
              rs.getInt(1), // 1: clinical_event_id
              rs.getString(2), // 2: key
              rs.getString(3) // 3: value
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final Map<String, String> SORT_COLUMNS =
      Map.of(
          "clinicalEventId", "clinical_event_derived.clinical_event_id",
          "eventType", "clinical_event_derived.event_type",
          "patientId", "patient.stable_id",
          "studyId", "cancer_study.cancer_study_identifier",
          "startDate", "clinical_event_derived.start_date",
          "stopDate", "clinical_event_derived.stop_date");

  private final JdbcClient jdbcClient;

  public JdbcClinicalEventRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<ClinicalEventTypeCount> getClinicalEventTypeCounts(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingPatientId(
            "patient_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT event_type, cast(count(DISTINCT patient_unique_id) AS Int32) "
            + "FROM clinical_event_data_derived WHERE "
            + filterPredicate
            + " GROUP BY event_type SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(EVENT_TYPE_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<ClinicalEvent> getPatientClinicalEvents(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return queryClinicalEvents(
        studyId, patientId, projection, pageSize, pageNumber, sortBy, direction);
  }

  @Override
  public CountMeta getMetaPatientClinicalEvents(String studyId, String patientId) {
    String sql =
        """
        SELECT COUNT(*)
        FROM clinical_event_derived
        INNER JOIN patient ON clinical_event_derived.patient_id = patient.internal_id
        INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
          AND patient.stable_id = :patientId
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("studyId", studyId)
        .param("patientId", patientId)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<ClinicalEvent> getStudyClinicalEvents(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return queryClinicalEvents(
        studyId, null, projection, pageSize, pageNumber, sortBy, direction);
  }

  @Override
  public CountMeta getMetaStudyClinicalEvents(String studyId) {
    String sql =
        """
        SELECT COUNT(*)
        FROM clinical_event_derived
        INNER JOIN patient ON clinical_event_derived.patient_id = patient.internal_id
        INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("studyId", studyId)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<ClinicalEventData> getDataOfClinicalEvents(Collection<Integer> clinicalEventIds) {
    if (clinicalEventIds == null || clinicalEventIds.isEmpty()) {
      return List.of();
    }
    String sql =
        """
        SELECT
            clinical_event_data.clinical_event_id,
            clinical_event_data.key,
            clinical_event_data.value
        FROM clinical_event_data
        WHERE clinical_event_data.clinical_event_id IN (:clinicalEventIds)
        ORDER BY clinical_event_data.clinical_event_id ASC, clinical_event_data.key ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("clinicalEventIds", clinicalEventIds)
        .query(EVENT_DATA_ROW_MAPPER)
        .list();
  }

  private List<ClinicalEvent> queryClinicalEvents(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    boolean idOnly = projection == ProjectionType.ID;
    StringBuilder sql =
        new StringBuilder(
            idOnly
                ? """
                  SELECT
                      clinical_event_derived.clinical_event_id,
                      clinical_event_derived.event_type,
                      patient.stable_id,
                      cancer_study.cancer_study_identifier
                  """
                : """
                  SELECT
                      clinical_event_derived.clinical_event_id,
                      clinical_event_derived.event_type,
                      patient.stable_id,
                      cancer_study.cancer_study_identifier,
                      clinical_event_derived.start_date,
                      clinical_event_derived.stop_date
                  """);
    sql.append(
        """
        FROM clinical_event_derived
        INNER JOIN patient ON clinical_event_derived.patient_id = patient.internal_id
        INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
        """);

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (patientId != null && !patientId.isBlank()) {
      sql.append(" AND patient.stable_id = :patientId");
      params.put("patientId", patientId);
    }

    if (sortBy != null && !sortBy.isBlank() && !idOnly) {
      String safeCol =
          SORT_COLUMNS.getOrDefault(sortBy, "clinical_event_derived.clinical_event_id");
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY clinical_event_derived.clinical_event_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    List<ClinicalEvent> events =
        jdbcClient
            .sql(sql.toString())
            .params(params)
            .query(idOnly ? ID_EVENT_ROW_MAPPER : SUMMARY_EVENT_ROW_MAPPER)
            .list();

    if (projection == ProjectionType.DETAILED && !events.isEmpty()) {
      List<Integer> eventIds = events.stream().map(ClinicalEvent::clinicalEventId).toList();
      List<ClinicalEventData> eventData = getDataOfClinicalEvents(eventIds);
      Map<Integer, List<ClinicalEventData>> dataByEventId = new LinkedHashMap<>();
      for (ClinicalEventData item : eventData) {
        dataByEventId.computeIfAbsent(item.clinicalEventId(), k -> new ArrayList<>()).add(item);
      }
      return events.stream()
          .map(
              ev ->
                  ev.withAttributes(
                      dataByEventId.getOrDefault(ev.clinicalEventId(), List.of())))
          .toList();
    }
    return events;
  }
}