package org.cbioportal.domain.cohort.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.cohort.CaseListDataCount;
import org.cbioportal.domain.cohort.CohortSortField;
import org.cbioportal.domain.cohort.Patient;
import org.cbioportal.domain.cohort.PatientIdentifier;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.StringDeduplicator;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPatientRepository implements PatientRepository {

  private static final RowMapper<Patient> SUMMARY_PATIENT_ROW_MAPPER =
      (rs, rowNum) ->
          Patient.summary(
              rs.getInt(1), // 1: patient.internal_id
              rs.getString(2), // 2: patient.stable_id
              rs.getInt(3), // 3: patient.cancer_study_id
              rs.getString(4) // 4: cancer_study.cancer_study_identifier
              );

  private static final RowMapper<Patient> DETAILED_PATIENT_ROW_MAPPER =
      (rs, rowNum) -> {
        Timestamp importTs = rs.getTimestamp(13); // 13: cancer_study.import_date
        CancerStudyMetadata studyMeta =
            CancerStudyMetadata.summary(
                rs.getInt(3), // 3: cancer_study_id
                rs.getString(4), // 4: cancer_study_identifier
                rs.getString(5), // 5: type_of_cancer_id
                rs.getString(6), // 6: name
                rs.getString(7), // 7: description
                rs.getBoolean(8), // 8: public
                rs.getString(9), // 9: pmid
                rs.getString(10), // 10: citation
                rs.getString(11), // 11: groups
                rs.getInt(12), // 12: status
                importTs != null ? new Date(importTs.getTime()) : null,
                0,
                rs.getString(14) // 14: reference_genome.name
                );
        return Patient.detailed(
            rs.getInt(1), // 1: patient.internal_id
            rs.getString(2), // 2: patient.stable_id
            rs.getInt(3), // 3: patient.cancer_study_id
            rs.getString(4), // 4: cancer_study.cancer_study_identifier
            studyMeta);
      };

  private static final RowMapper<CaseListDataCount> CASE_LIST_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new CaseListDataCount(
              rs.getString(1), // 1: label (sl.name)
              rs.getString(2), // 2: value (suffix of sl.stable_id)
              rs.getLong(3) // 3: count(sample_id)
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final String SELECT_SUMMARY_SQL =
      """
      SELECT
          patient.internal_id,
          patient.stable_id,
          patient.cancer_study_id,
          cancer_study.cancer_study_identifier
      FROM patient
      INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private static final String SELECT_DETAILED_SQL =
      """
      SELECT
          patient.internal_id,
          patient.stable_id,
          patient.cancer_study_id,
          cancer_study.cancer_study_identifier,
          cancer_study.type_of_cancer_id,
          cancer_study.name,
          cancer_study.description,
          cancer_study.public,
          cancer_study.pmid,
          cancer_study.citation,
          cancer_study.groups,
          cancer_study.status,
          cancer_study.import_date,
          reference_genome.name
      FROM patient
      INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcPatientRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public int getFilteredPatientCount(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT count(DISTINCT patient_unique_id) FROM sample_derived WHERE "
            + filterPredicate
            + " SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  @Override
  public List<CaseListDataCount> getCaseListDataCounts(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "s.sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT sl.name AS label, "
            + "replaceOne(sl.stable_id, concat(s.cancer_study_identifier, '_'), '') AS value, "
            + "count(sll.sample_id) AS count "
            + "FROM sample_list_list AS sll "
            + "LEFT JOIN sample_derived AS s ON sll.sample_id = s.internal_id "
            + "LEFT JOIN sample_list AS sl ON sll.list_id = sl.list_id "
            + "WHERE "
            + filterPredicate
            + " AND sl.name != '' "
            + "GROUP BY s.cancer_study_identifier, sl.stable_id, sl.name "
            + "SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(CASE_LIST_COUNT_ROW_MAPPER).list();
  }

  @Override
  public Optional<Patient> getPatientInStudy(
      String studyId, String patientId, ProjectionType projection) {
    boolean detailed = projection == ProjectionType.DETAILED;
    String sql =
        (detailed ? SELECT_DETAILED_SQL : SELECT_SUMMARY_SQL)
            + """
             WHERE patient.stable_id = :patientId
               AND cancer_study.cancer_study_identifier = :studyId
             LIMIT 1
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("patientId", patientId)
        .param("studyId", studyId)
        .query(detailed ? DETAILED_PATIENT_ROW_MAPPER : SUMMARY_PATIENT_ROW_MAPPER)
        .optional();
  }

  @Override
  public boolean existsInStudy(String studyId, String patientId) {
    String sql =
        """
        SELECT 1
        FROM patient
        INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
        WHERE patient.stable_id = :patientId
          AND cancer_study.cancer_study_identifier = :studyId
        LIMIT 1
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("patientId", patientId)
        .param("studyId", studyId)
        .query((rs, rowNum) -> rs.getInt(1))
        .optional()
        .isPresent();
  }

  @Override
  public List<Patient> getPatients(
      Collection<String> studyIds,
      Collection<PatientIdentifier> patientIdentifiers,
      String keyword,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    boolean detailed = projection == ProjectionType.DETAILED;
    StringBuilder sql = new StringBuilder(detailed ? SELECT_DETAILED_SQL : SELECT_SUMMARY_SQL);
    Map<String, Object> params = new LinkedHashMap<>();

    appendKeywordJoinAndWhere(sql, params, studyIds, patientIdentifiers, keyword);

    if (keyword != null && !keyword.isBlank()) {
      params.put("kwPrefix", keyword.trim() + "%");
      sql.append(
          " ORDER BY CASE WHEN patient.stable_id ILIKE :kwPrefix THEN 0 ELSE 1 END, patient.stable_id ASC");
    } else if (projection == ProjectionType.ID) {
      sql.append(" ORDER BY patient.stable_id ASC");
    } else if (sortBy != null && !sortBy.isBlank()) {
      String safeCol = CohortSortField.resolvePatientSortColumn(sortBy);
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY patient.stable_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(detailed ? DETAILED_PATIENT_ROW_MAPPER : SUMMARY_PATIENT_ROW_MAPPER)
        .list();
  }

  @Override
  public CountMeta getMetaPatients(
      Collection<String> studyIds,
      Collection<PatientIdentifier> patientIdentifiers,
      String keyword) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT COUNT(*)
            FROM patient
            INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
            INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    appendKeywordJoinAndWhere(sql, params, studyIds, patientIdentifiers, keyword);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public List<Patient> getPatientsOfSamples(Collection<SampleIdentifier> sampleIdentifiers) {
    if (sampleIdentifiers == null || sampleIdentifiers.isEmpty()) {
      return List.of();
    }
    List<String> compositeKeys =
        sampleIdentifiers.stream()
            .map(SampleIdentifier::toCompositeClickHouseKey)
            .distinct()
            .toList();
    String sql =
        """
        SELECT DISTINCT
            patient_internal_id,
            patient_stable_id,
            0,
            cancer_study_identifier
        FROM sample_derived
        WHERE sample_unique_id IN (:compositeKeys)
        SETTINGS use_query_cache = 1
        """;
    StringDeduplicator deduplicator = new StringDeduplicator(64);
    return jdbcClient
        .sql(sql)
        .param("compositeKeys", compositeKeys)
        .query(
            (rs, rowNum) ->
                Patient.summary(
                    rs.getInt(1), // 1: patient_internal_id
                    rs.getString(2), // 2: patient_stable_id
                    rs.getInt(3), // 3: 0
                    deduplicator.intern(rs.getString(4)) // 4: cancer_study_identifier
                    ))
        .list();
  }

  private static void appendKeywordJoinAndWhere(
      StringBuilder sql,
      Map<String, Object> params,
      Collection<String> studyIds,
      Collection<PatientIdentifier> patientIdentifiers,
      String keyword) {
    boolean hasKeyword = keyword != null && !keyword.isBlank();
    if (hasKeyword) {
      sql.append(" INNER JOIN sample ON patient.internal_id = sample.patient_id");
    }

    List<String> predicates = new ArrayList<>();
    if (!hasKeyword) {
      if (patientIdentifiers != null && !patientIdentifiers.isEmpty()) {
        List<String> keys =
            patientIdentifiers.stream()
                .map(PatientIdentifier::toColonCompositeKey)
                .distinct()
                .toList();
        params.put("patientCompositeKeys", keys);
        predicates.add(
            "concat(cancer_study.cancer_study_identifier, ':', patient.stable_id) IN (:patientCompositeKeys)");
      } else if (studyIds != null && !studyIds.isEmpty()) {
        params.put("studyIds", studyIds);
        predicates.add("cancer_study.cancer_study_identifier IN (:studyIds)");
      }
    } else {
      String[] tokens = keyword.trim().split("\\s+");
      for (int i = 0; i < tokens.length; i++) {
        String key = "kw" + i;
        params.put(key, "%" + tokens[i] + "%");
        predicates.add(
            "(patient.stable_id ILIKE :" + key + " OR sample.stable_id ILIKE :" + key + ")");
      }
      if (studyIds != null && !studyIds.isEmpty()) {
        params.put("studyIds", studyIds);
        predicates.add("cancer_study.cancer_study_identifier IN (:studyIds)");
      }
    }

    if (!predicates.isEmpty()) {
      sql.append(" WHERE ").append(String.join(" AND ", predicates));
    }
  }
}
