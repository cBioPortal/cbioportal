package org.cbioportal.domain.cohort.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.domain.cohort.CohortSortField;
import org.cbioportal.domain.cohort.Patient;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSampleRepository implements SampleRepository {

  private static final RowMapper<Sample> FILTERED_SAMPLE_ROW_MAPPER =
      (rs, rowNum) ->
          Sample.filteredIdOnly(
              rs.getInt(1), // 1: internal_id
              rs.getString(2), // 2: sample_stable_id
              rs.getString(3), // 3: patient_stable_id
              rs.getString(4) // 4: cancer_study_identifier
              );

  private static final RowMapper<Sample> ID_SAMPLE_ROW_MAPPER =
      (rs, rowNum) ->
          Sample.idProjection(
              rs.getInt(1), // 1: sample_derived.internal_id
              rs.getString(2), // 2: sample_stable_id
              rs.getString(3), // 3: patient_stable_id
              rs.getString(4), // 4: sample_derived.cancer_study_identifier
              rs.getString(5), // 5: sample_unique_id_base64
              rs.getString(6) // 6: patient_unique_id_base64
              );

  private static final RowMapper<Sample> SUMMARY_SAMPLE_ROW_MAPPER =
      (rs, rowNum) ->
          Sample.summaryProjection(
              rs.getInt(1), // 1: sample_derived.internal_id
              rs.getString(2), // 2: sample_stable_id
              rs.getString(7), // 7: sample_type
              rs.getInt(8), // 8: patient_internal_id
              rs.getString(3), // 3: patient_stable_id
              rs.getString(4), // 4: sample_derived.cancer_study_identifier
              rs.getString(5), // 5: sample_unique_id_base64
              rs.getString(6) // 6: patient_unique_id_base64
              );

  private static final RowMapper<Sample> DETAILED_SAMPLE_ROW_MAPPER =
      (rs, rowNum) -> {
        int internalId = rs.getInt(1); // 1: sample_derived.internal_id
        String sampleId = rs.getString(2); // 2: sample_stable_id
        String patientId = rs.getString(3); // 3: patient_stable_id
        String studyId = rs.getString(4); // 4: sample_derived.cancer_study_identifier
        String uniqueSampleKey = rs.getString(5); // 5: sample_unique_id_base64
        String uniquePatientKey = rs.getString(6); // 6: patient_unique_id_base64
        String sampleType = rs.getString(7); // 7: sample_type
        int patientInternalId = rs.getInt(8); // 8: patient_internal_id
        boolean sequenced = rs.getBoolean(9); // 9: sequenced
        boolean cnaSegmentPresent = rs.getBoolean(10); // 10: copy_number_segment_present
        int cancerStudyId = rs.getInt(11); // 11: cs.cancer_study_id
        String typeOfCancerId = rs.getString(12); // 12: cs.type_of_cancer_id
        String studyName = rs.getString(13); // 13: cs.name
        String studyDescription = rs.getString(14); // 14: cs.description
        boolean publicStudy = rs.getBoolean(15); // 15: cs.public
        String pmid = rs.getString(16); // 16: cs.pmid
        String citation = rs.getString(17); // 17: cs.citation
        String groups = rs.getString(18); // 18: cs.groups
        int status = rs.getInt(19); // 19: cs.status
        Timestamp importTs = rs.getTimestamp(20); // 20: cs.import_date
        String referenceGenome = rs.getString(21); // 21: rg.name

        CancerStudyMetadata studyMeta =
            CancerStudyMetadata.summary(
                cancerStudyId,
                studyId,
                typeOfCancerId,
                studyName,
                studyDescription,
                publicStudy,
                pmid,
                citation,
                groups,
                status,
                importTs != null ? new Date(importTs.getTime()) : null,
                0,
                referenceGenome);

        Patient patient =
            Patient.detailed(patientInternalId, patientId, cancerStudyId, studyId, studyMeta);

        return Sample.detailedProjection(
            internalId,
            sampleId,
            sampleType,
            patientInternalId,
            patientId,
            patient,
            studyId,
            sequenced,
            cnaSegmentPresent,
            uniqueSampleKey,
            uniquePatientKey);
      };

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final String SELECT_ID_SQL =
      """
      SELECT
          sample_derived.internal_id,
          sample_stable_id,
          patient_stable_id,
          sample_derived.cancer_study_identifier,
          sample_unique_id_base64,
          patient_unique_id_base64
      FROM sample_derived
      """;

  private static final String SELECT_SUMMARY_SQL =
      """
      SELECT
          sample_derived.internal_id,
          sample_stable_id,
          patient_stable_id,
          sample_derived.cancer_study_identifier,
          sample_unique_id_base64,
          patient_unique_id_base64,
          sample_type,
          patient_internal_id
      FROM sample_derived
      """;

  private static final String SELECT_DETAILED_SQL =
      """
      SELECT
          sample_derived.internal_id,
          sample_stable_id,
          patient_stable_id,
          sample_derived.cancer_study_identifier,
          sample_unique_id_base64,
          patient_unique_id_base64,
          sample_type,
          patient_internal_id,
          sequenced,
          copy_number_segment_present,
          cs.cancer_study_id,
          cs.type_of_cancer_id,
          cs.name,
          cs.description,
          cs.public,
          cs.pmid,
          cs.citation,
          cs.groups,
          cs.status,
          cs.import_date,
          rg.name
      FROM sample_derived
      INNER JOIN patient AS p ON patient_internal_id = p.internal_id
      INNER JOIN cancer_study AS cs ON p.cancer_study_id = cs.cancer_study_id
      INNER JOIN reference_genome AS rg ON cs.reference_genome_id = rg.reference_genome_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcSampleRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<Sample> getFilteredSamples(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT internal_id, sample_stable_id, patient_stable_id, cancer_study_identifier "
            + "FROM sample_derived WHERE "
            + filterPredicate
            + " ORDER BY sample_stable_id ASC SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(FILTERED_SAMPLE_ROW_MAPPER).list();
  }

  @Override
  public Stream<Sample> streamFilteredSamples(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT internal_id, sample_stable_id, patient_stable_id, cancer_study_identifier "
            + "FROM sample_derived WHERE "
            + filterPredicate
            + " ORDER BY sample_stable_id ASC";
    return jdbcClient.sql(sql).params(params).query(FILTERED_SAMPLE_ROW_MAPPER).stream();
  }

  @Override
  public int getFilteredSamplesCount(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE "
            + filterPredicate
            + " SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  @Override
  public List<Sample> fetchSamples(
      List<String> studyIds, List<String> sampleIds, ProjectionType projection) {
    if (studyIds == null || studyIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql = new StringBuilder(selectClause(projection));
    Map<String, Object> params = new LinkedHashMap<>();
    appendCaseAndStudyWhere(sql, params, studyIds, sampleIds, null, null);
    sql.append(" ORDER BY sample_stable_id ASC SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(rowMapper(projection)).list();
  }

  @Override
  public List<Sample> fetchSamplesBySampleListIds(
      Collection<String> sampleListIds, ProjectionType projection) {
    if (sampleListIds == null || sampleListIds.isEmpty()) {
      return List.of();
    }
    String sql =
        selectClause(projection)
            + """
             WHERE sample_derived.internal_id IN (
                 SELECT sample_list_list.sample_id
                 FROM sample_list_list
                 INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
                 WHERE sample_list.stable_id IN (:sampleListIds)
             )
             ORDER BY sample_derived.cancer_study_identifier ASC, sample_stable_id ASC
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("sampleListIds", sampleListIds)
        .query(rowMapper(projection))
        .list();
  }

  @Override
  public CountMeta fetchMetaSamples(List<String> studyIds, List<String> sampleIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return new CountMeta(0L);
    }
    StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM sample_derived");
    Map<String, Object> params = new LinkedHashMap<>();
    appendCaseAndStudyWhere(sql, params, studyIds, sampleIds, null, null);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public CountMeta fetchMetaSamplesBySampleListIds(Collection<String> sampleListIds) {
    if (sampleListIds == null || sampleListIds.isEmpty()) {
      return new CountMeta(0L);
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM sample_derived
        WHERE sample_derived.internal_id IN (
            SELECT sample_list_list.sample_id
            FROM sample_list_list
            INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
            WHERE sample_list.stable_id IN (:sampleListIds)
        )
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("sampleListIds", sampleListIds)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<Sample> getAllSamplesInStudy(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return querySamples(
        List.of(studyId), null, null, null, projection, pageSize, pageNumber, sortBy, direction);
  }

  @Override
  public CountMeta getMetaSamplesInStudy(String studyId) {
    return fetchMetaSamples(List.of(studyId), null);
  }

  @Override
  public Optional<Sample> getSampleInStudy(String studyId, String sampleId) {
    String sql =
        SELECT_DETAILED_SQL
            + """
             WHERE sample_stable_id = :sampleId
               AND sample_derived.cancer_study_identifier = :studyId
             LIMIT 1
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("sampleId", sampleId)
        .param("studyId", studyId)
        .query(DETAILED_SAMPLE_ROW_MAPPER)
        .optional();
  }

  @Override
  public List<Sample> getAllSamplesOfPatientInStudy(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return querySamples(
        List.of(studyId),
        null,
        patientId,
        null,
        projection,
        pageSize,
        pageNumber,
        sortBy,
        direction);
  }

  @Override
  public CountMeta getMetaSamplesOfPatientInStudy(String studyId, String patientId) {
    String sql =
        """
        SELECT COUNT(*)
        FROM sample_derived
        WHERE sample_derived.cancer_study_identifier = :studyId
          AND patient_stable_id = :patientId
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
  public List<Sample> getAllSamples(
      String keyword,
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sort,
      String direction) {
    List<String> studyList = studyIds == null ? null : List.copyOf(studyIds);
    return querySamples(
        studyList, null, null, keyword, projection, pageSize, pageNumber, sort, direction);
  }

  @Override
  public CountMeta getMetaSamples(String keyword, Collection<String> studyIds) {
    if (studyIds != null && studyIds.isEmpty()) {
      return new CountMeta(0L);
    }
    StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM sample_derived");
    Map<String, Object> params = new LinkedHashMap<>();
    List<String> studyList = studyIds == null ? null : List.copyOf(studyIds);
    appendCaseAndStudyWhere(sql, params, studyList, null, null, keyword);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  private List<Sample> querySamples(
      List<String> studyIds,
      List<String> sampleIds,
      String patientId,
      String keyword,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (studyIds != null && studyIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql = new StringBuilder(selectClause(projection));
    Map<String, Object> params = new LinkedHashMap<>();
    appendCaseAndStudyWhere(sql, params, studyIds, sampleIds, patientId, keyword);
    appendSortAndLimit(sql, params, projection, keyword, sortBy, direction, pageSize, pageNumber);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(rowMapper(projection)).list();
  }

  private static void appendCaseAndStudyWhere(
      StringBuilder sql,
      Map<String, Object> params,
      List<String> studyIds,
      List<String> sampleIds,
      String patientId,
      String keyword) {
    List<String> predicates = new ArrayList<>();

    if (sampleIds == null && studyIds != null && !studyIds.isEmpty()) {
      params.put("studyIds", studyIds);
      predicates.add("sample_derived.cancer_study_identifier IN (:studyIds)");
    } else if (sampleIds != null
        && !sampleIds.isEmpty()
        && studyIds != null
        && !studyIds.isEmpty()) {
      Set<String> distinctStudies = new LinkedHashSet<>(studyIds);
      if (distinctStudies.size() == 1) {
        params.put("singleStudyId", distinctStudies.iterator().next());
        params.put("sampleIds", sampleIds);
        predicates.add("sample_derived.cancer_study_identifier = :singleStudyId");
        predicates.add("sample_stable_id IN (:sampleIds)");
      } else {
        int pairCount = Math.min(studyIds.size(), sampleIds.size());
        List<String> tuples = new ArrayList<>(pairCount);
        for (int i = 0; i < pairCount; i++) {
          tuples.add(studyIds.get(i) + "_" + sampleIds.get(i));
        }
        params.put("studyAndSampleTuples", tuples);
        predicates.add("sample_unique_id IN (:studyAndSampleTuples)");
      }
    }

    if (patientId != null && !patientId.isBlank()) {
      params.put("patientId", patientId);
      predicates.add("patient_stable_id = :patientId");
    }

    if (keyword != null && !keyword.isBlank()) {
      String[] tokens = keyword.trim().split("\\s+");
      for (int i = 0; i < tokens.length; i++) {
        String key = "kw" + i;
        params.put(key, "%" + tokens[i] + "%");
        predicates.add("sample_stable_id ILIKE :" + key);
      }
    }

    if (!predicates.isEmpty()) {
      sql.append(" WHERE ").append(String.join(" AND ", predicates));
    }
  }

  private static void appendSortAndLimit(
      StringBuilder sql,
      Map<String, Object> params,
      ProjectionType projection,
      String keyword,
      String sortBy,
      String direction,
      int pageSize,
      int pageNumber) {
    if (keyword != null && !keyword.isBlank()) {
      params.put("kwPrefix", keyword.trim() + "%");
      sql.append(" ORDER BY if(sample_stable_id ILIKE :kwPrefix, 0, 1), sample_stable_id ASC");
    } else if (sortBy != null && !sortBy.isBlank() && projection != ProjectionType.ID) {
      String safeCol = CohortSortField.resolveSampleSortColumn(sortBy);
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY sample_stable_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
  }

  private static List<String> resolveFilterStudyIds(StudyViewFilterContext ctx) {
    if (ctx.customDataFilterCancerStudies() != null
        && !ctx.customDataFilterCancerStudies().isEmpty()) {
      return ctx.customDataFilterCancerStudies();
    }
    return ctx.studyIds() != null ? ctx.studyIds() : List.of();
  }

  private static String selectClause(ProjectionType projection) {
    return switch (projection) {
      case ID -> SELECT_ID_SQL;
      case DETAILED -> SELECT_DETAILED_SQL;
      case SUMMARY, META -> SELECT_SUMMARY_SQL;
    };
  }

  private static RowMapper<Sample> rowMapper(ProjectionType projection) {
    return switch (projection) {
      case ID -> ID_SAMPLE_ROW_MAPPER;
      case DETAILED -> DETAILED_SAMPLE_ROW_MAPPER;
      case SUMMARY, META -> SUMMARY_SAMPLE_ROW_MAPPER;
    };
  }
}
