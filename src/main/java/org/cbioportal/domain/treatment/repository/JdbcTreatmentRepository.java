package org.cbioportal.domain.treatment.repository;

import java.sql.Array;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.cbioportal.domain.treatment.ClinicalEventSample;
import org.cbioportal.domain.treatment.PatientTreatment;
import org.cbioportal.domain.treatment.SampleTreatment;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTreatmentRepository implements TreatmentRepository {

  private static final RowMapper<PatientTreatment> PATIENT_TREATMENT_ROW_MAPPER =
      (rs, rowNum) ->
          new PatientTreatment(
              rs.getString(1), // 1: treatment (value)
              rs.getInt(2) // 2: count(DISTINCT patient_unique_id)
              );

  private static final RowMapper<SampleTreatment> SUMMARY_SAMPLE_TREATMENT_ROW_MAPPER =
      (rs, rowNum) ->
          new SampleTreatment(
              rs.getString(1), // 1: treatment
              rs.getInt(2), // 2: preSampleCount
              rs.getInt(3), // 3: postSampleCount
              List.of(),
              List.of());

  private static final RowMapper<SampleTreatment> DETAILED_SAMPLE_TREATMENT_ROW_MAPPER =
      (rs, rowNum) ->
          new SampleTreatment(
              rs.getString(1), // 1: treatment
              rs.getInt(2), // 2: preSampleCount
              rs.getInt(3), // 3: postSampleCount
              parseEncodedSamplesArray(rs.getArray(4)), // 4: preSamples
              parseEncodedSamplesArray(rs.getArray(5)) // 5: postSamples
              );

  private final JdbcClient jdbcClient;

  public JdbcTreatmentRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<PatientTreatment> getPatientTreatments(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String studyScope = appendStudyScope(studyViewFilterContext, params);
    String patientFilter =
        StudyViewFilterSqlBuilder.applyUsingPatientId(
            "patient_unique_id", studyViewFilterContext, params);

    String sql =
        "SELECT value AS treatment, cast(count(DISTINCT patient_unique_id) AS Int32) AS count "
            + "FROM clinical_event_data_derived WHERE "
            + studyScope
            + "lower(event_type) = 'treatment' AND key = 'AGENT' AND "
            + patientFilter
            + " GROUP BY value SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(PATIENT_TREATMENT_ROW_MAPPER).list();
  }

  @Override
  public int getTotalPatientTreatmentCount(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String studyScope = appendStudyScope(studyViewFilterContext, params);
    String patientFilter =
        StudyViewFilterSqlBuilder.applyUsingPatientId(
            "patient_unique_id", studyViewFilterContext, params);

    String sql =
        "SELECT cast(count(DISTINCT patient_unique_id) AS Int32) FROM sample_derived "
            + "WHERE patient_unique_id IN ("
            + "SELECT patient_unique_id FROM clinical_event_data_derived WHERE "
            + studyScope
            + "lower(event_type) = 'treatment' AND key = 'AGENT' AND "
            + patientFilter
            + ") SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  @Override
  public List<SampleTreatment> getSampleTreatments(
      StudyViewFilterContext studyViewFilterContext, ProjectionType projection) {
    Map<String, Object> params = new LinkedHashMap<>();
    String studyScope = appendStudyScope(studyViewFilterContext, params);
    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    boolean detailed = projection == ProjectionType.DETAILED;

    String arraySelect =
        detailed
            ? ", groupArrayIf(concat(ced.sample_id, '\\t', ced.patient_unique_id, '\\t', toString(ifNull(ced.time_taken, 0)), '\\t', ced.cancer_study_identifier), ced.time_taken <= treatments.treatment_time_taken) AS preSamples"
                + ", groupArrayIf(concat(ced.sample_id, '\\t', ced.patient_unique_id, '\\t', toString(ifNull(ced.time_taken, 0)), '\\t', ced.cancer_study_identifier), ced.time_taken > treatments.treatment_time_taken) AS postSamples "
            : " ";

    String sql =
        "WITH sample_acquisition_events AS ("
            + "SELECT ced.value AS sample_id, ced.patient_unique_id AS patient_unique_id, "
            + "min(ced.start_date) AS time_taken, ced.cancer_study_identifier AS cancer_study_identifier "
            + "FROM clinical_event_data_derived AS ced WHERE "
            + studyScope
            + "(event_type ILIKE 'Sample Acquisition' OR event_type ILIKE 'SPECIMEN') AND key = 'SAMPLE_ID' "
            + "GROUP BY patient_unique_id, ced.value, cancer_study_identifier"
            + "), treatments AS ("
            + "SELECT patient_unique_id, value AS treatment, argMin(start_date, start_date) AS treatment_time_taken "
            + "FROM clinical_event_data_derived WHERE "
            + studyScope
            + "lower(event_type) = 'treatment' AND key = 'AGENT' GROUP BY patient_unique_id, value"
            + ") SELECT treatments.treatment AS treatment, "
            + "cast(countIf(ced.sample_id, ced.time_taken <= treatments.treatment_time_taken) AS Int32) AS preSampleCount, "
            + "cast(countIf(ced.sample_id, ced.time_taken > treatments.treatment_time_taken) AS Int32) AS postSampleCount"
            + arraySelect
            + "FROM sample_acquisition_events AS ced "
            + "INNER JOIN treatments ON treatments.patient_unique_id = ced.patient_unique_id "
            + "WHERE concat(ced.cancer_study_identifier, '_', ced.sample_id) IN ("
            + sampleCohortSubquery
            + ") GROUP BY treatments.treatment SETTINGS use_query_cache = 1";

    return jdbcClient
        .sql(sql)
        .params(params)
        .query(
            detailed ? DETAILED_SAMPLE_TREATMENT_ROW_MAPPER : SUMMARY_SAMPLE_TREATMENT_ROW_MAPPER)
        .list();
  }

  @Override
  public int getTotalSampleTreatmentCount(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String studyScope = appendStudyScope(studyViewFilterContext, params);
    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);

    String sql =
        "SELECT cast(count(DISTINCT ced.value) AS Int32) "
            + "FROM clinical_event_data_derived AS ced WHERE "
            + studyScope
            + "(event_type ILIKE 'Sample Acquisition' OR event_type ILIKE 'SPECIMEN') "
            + "AND key = 'SAMPLE_ID' "
            + "AND concat(ced.cancer_study_identifier, '_', ced.value) IN ("
            + sampleCohortSubquery
            + ") AND patient_unique_id IN ("
            + "SELECT patient_unique_id FROM clinical_event_data_derived WHERE "
            + studyScope
            + "lower(event_type) = 'treatment' AND key = 'AGENT' "
            + "AND patient_unique_id IN (SELECT patient_unique_id FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + "))) SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  private static String appendStudyScope(
      StudyViewFilterContext ctx, Map<String, Object> params) {
    List<String> studyIds = ctx.effectiveStudyIds();
    if (studyIds.isEmpty()) {
      return "";
    }
    params.put("tx_studyIds", studyIds);
    return "cancer_study_identifier IN (:tx_studyIds) AND ";
  }

  private static List<ClinicalEventSample> parseEncodedSamplesArray(Array sqlArray)
      throws SQLException {
    if (sqlArray == null) {
      return List.of();
    }
    Object raw = sqlArray.getArray();
    if (!(raw instanceof Object[] items) || items.length == 0) {
      return List.of();
    }
    List<ClinicalEventSample> parsed = new ArrayList<>(items.length);
    for (Object item : items) {
      if (item == null) {
        continue;
      }
      String[] parts = item.toString().split("\t", -1);
      if (parts.length < 4) {
        continue;
      }
      String sampleId = parts[0];
      String patientUniqueId = parts[1];
      int timeTaken = 0;
      try {
        timeTaken = Integer.parseInt(parts[2]);
      } catch (NumberFormatException ignored) {
      }
      String studyId = parts[3];
      String studyPrefix = studyId + "_";
      String patientId =
          patientUniqueId.startsWith(studyPrefix)
              ? patientUniqueId.substring(studyPrefix.length())
              : patientUniqueId;
      parsed.add(ClinicalEventSample.of(sampleId, patientId, timeTaken, studyId));
    }
    return List.copyOf(parsed);
  }
}