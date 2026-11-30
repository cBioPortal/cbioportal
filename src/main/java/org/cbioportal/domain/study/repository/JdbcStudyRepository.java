package org.cbioportal.domain.study.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.CancerType;
import org.cbioportal.domain.study.ResourceCount;
import org.cbioportal.domain.study.StudySortField;
import org.cbioportal.domain.study.StudyStatusRecord;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcStudyRepository implements StudyRepository {

  private static final RowMapper<CancerStudyMetadata> DETAILED_METADATA_ROW_MAPPER =
      (rs, rowNum) -> {
        int cancerStudyId = rs.getInt(1); // 1: cancer_study_id
        String studyId = rs.getString(2); // 2: cancer_study_identifier
        String typeOfCancerId = rs.getString(3); // 3: type_of_cancer_id
        String name = rs.getString(4); // 4: name
        String description = rs.getString(5); // 5: description
        boolean publicStudy = rs.getBoolean(6); // 6: public
        String pmid = rs.getString(7); // 7: pmid
        String citation = rs.getString(8); // 8: citation
        String groups = rs.getString(9); // 9: groups
        int status = rs.getInt(10); // 10: status
        Timestamp importTs = rs.getTimestamp(11); // 11: import_date
        String referenceGenome = rs.getString(12); // 12: reference_genome_name
        int allSampleCount = rs.getInt(13); // 13: allSampleCount
        int sequencedSampleCount = rs.getInt(14); // 14: sequencedSampleCount
        int cnaSampleCount = rs.getInt(15); // 15: cnaSampleCount
        int mrnaRnaSeqV2SampleCount = rs.getInt(16); // 16: mrnaRnaSeqV2SampleCount
        int miRnaSampleCount = rs.getInt(17); // 17: miRnaSampleCount
        int mrnaMicroarraySampleCount = rs.getInt(18); // 18: mrnaMicroarraySampleCount
        int methylationHm27SampleCount = rs.getInt(19); // 19: methylationHm27SampleCount
        int rppaSampleCount = rs.getInt(20); // 20: rppaSampleCount
        int massSpectrometrySampleCount = rs.getInt(21); // 21: massSpectrometrySampleCount
        int completeSampleCount = rs.getInt(22); // 22: completeSampleCount
        int mrnaRnaSeqSampleCount = rs.getInt(23); // 23: mrnaRnaSeqSampleCount
        int treatmentCount = rs.getInt(24); // 24: treatmentCount
        int structuralVariantCount = rs.getInt(25); // 25: structuralVariantCount
        String cancerTypeName = rs.getString(26); // 26: type_of_cancer_name
        String cancerTypeColor = rs.getString(27); // 27: type_of_cancer_dedicated_color
        String cancerTypeShortName = rs.getString(28); // 28: type_of_cancer_short_name
        String cancerTypeParent = rs.getString(29); // 29: type_of_cancer_parent

        CancerType cancerType =
            new CancerType(
                typeOfCancerId,
                cancerTypeName,
                cancerTypeColor,
                cancerTypeShortName,
                cancerTypeParent);

        return new CancerStudyMetadata(
            cancerStudyId,
            studyId,
            typeOfCancerId,
            name,
            description,
            publicStudy,
            pmid,
            citation,
            groups,
            status,
            importTs != null ? new Date(importTs.getTime()) : null,
            allSampleCount,
            sequencedSampleCount,
            cnaSampleCount,
            mrnaRnaSeqSampleCount,
            mrnaRnaSeqV2SampleCount,
            mrnaMicroarraySampleCount,
            miRnaSampleCount,
            methylationHm27SampleCount,
            rppaSampleCount,
            massSpectrometrySampleCount,
            completeSampleCount,
            referenceGenome,
            treatmentCount,
            structuralVariantCount,
            cancerType,
            List.of());
      };

  private static final RowMapper<CancerStudyMetadata> SUMMARY_METADATA_ROW_MAPPER =
      (rs, rowNum) -> {
        Timestamp importTs = rs.getTimestamp(11); // 11: import_date
        return CancerStudyMetadata.summary(
            rs.getInt(1), // 1: cancer_study_id
            rs.getString(2), // 2: cancer_study_identifier
            rs.getString(3), // 3: type_of_cancer_id
            rs.getString(4), // 4: name
            rs.getString(5), // 5: description
            rs.getBoolean(6), // 6: public
            rs.getString(7), // 7: pmid
            rs.getString(8), // 8: citation
            rs.getString(9), // 9: groups
            rs.getInt(10), // 10: status
            importTs != null ? new Date(importTs.getTime()) : null,
            rs.getInt(12), // 12: allSampleCount
            rs.getString(13) // 13: reference_genome_name
            );
      };

  private static final RowMapper<ResourceCount> RESOURCE_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceCount(
              rs.getString(1), // 1: resource_id
              rs.getString(2), // 2: display_name
              rs.getString(3), // 3: description
              rs.getString(4), // 4: resource_type
              rs.getString(5), // 5: priority
              rs.getBoolean(6), // 6: open_by_default
              rs.getString(7), // 7: cancer_study_identifier
              rs.getString(8), // 8: custom_metadata
              rs.getInt(9), // 9: sampleCount
              rs.getInt(10) // 10: patientCount
              );

  private static final RowMapper<CancerType> CANCER_TYPE_ROW_MAPPER =
      (rs, rowNum) ->
          new CancerType(
              rs.getString(1), // 1: type_of_cancer_id
              rs.getString(2), // 2: name
              rs.getString(3), // 3: dedicated_color
              rs.getString(4), // 4: short_name
              rs.getString(5) // 5: parent
              );

  private static final RowMapper<StudyStatusRecord> STUDY_STATUS_ROW_MAPPER =
      (rs, rowNum) ->
          new StudyStatusRecord(
              rs.getString(1), // 1: cancer_study_identifier
              rs.getBoolean(2), // 2: public
              rs.getString(3), // 3: groups
              rs.getInt(4) // 4: status
              );

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private static final String DETAILED_METADATA_BASE_SQL =
      """
      WITH sample_counts AS (
          SELECT
              sample_list.cancer_study_id AS cancer_study_id,
              countIf(stable_id = concat(study.cancer_study_identifier, '_all')) AS allSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_sequenced')) AS sequencedSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_cna')) AS cnaSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_rna_seq_v2_mrna')) AS mrnaRnaSeqV2SampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_microrna')) AS miRnaSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_mrna') AND stable_id != concat(study.cancer_study_identifier, '_rna_seq_v2_mrna')) AS mrnaMicroarraySampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_methylation_hm27')) AS methylationHm27SampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_rppa')) AS rppaSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_protein_quantification')) AS massSpectrometrySampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_3way_complete')) AS completeSampleCount,
              countIf(stable_id = concat(study.cancer_study_identifier, '_rna_seq_mrna')) AS mrnaRnaSeqSampleCount
          FROM sample_list_list
          INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
          INNER JOIN cancer_study AS study ON sample_list.cancer_study_id = study.cancer_study_id
          GROUP BY sample_list.cancer_study_id
      ),
      treatment AS (
          SELECT
              COUNT(DISTINCT patient_unique_id) AS count,
              cancer_study_identifier
          FROM clinical_event_data_derived
          WHERE event_type IN ('Treatment', 'TREATMENT')
          GROUP BY cancer_study_identifier
      ),
      sv AS (
          SELECT
              COUNT(DISTINCT sample_unique_id) AS count,
              cancer_study_identifier
          FROM genomic_event_derived
          WHERE variant_type = 'structural_variant'
          GROUP BY cancer_study_identifier
      )
      SELECT
          cs.cancer_study_id,
          cs.cancer_study_identifier,
          cs.type_of_cancer_id,
          cs.name,
          cs.description,
          cs.public,
          cs.pmid,
          cs.citation,
          cs.groups,
          cs.status,
          cs.import_date,
          reference_genome.name,
          sample_counts.allSampleCount,
          sample_counts.sequencedSampleCount,
          sample_counts.cnaSampleCount,
          sample_counts.mrnaRnaSeqV2SampleCount,
          sample_counts.miRnaSampleCount,
          sample_counts.mrnaMicroarraySampleCount,
          sample_counts.methylationHm27SampleCount,
          sample_counts.rppaSampleCount,
          sample_counts.massSpectrometrySampleCount,
          sample_counts.completeSampleCount,
          sample_counts.mrnaRnaSeqSampleCount,
          IFNULL(treatment.count, 0),
          IFNULL(sv.count, 0),
          type_of_cancer.name,
          type_of_cancer.dedicated_color,
          type_of_cancer.short_name,
          type_of_cancer.parent
      FROM cancer_study AS cs
      INNER JOIN reference_genome ON reference_genome.reference_genome_id = cs.reference_genome_id
      INNER JOIN type_of_cancer ON cs.type_of_cancer_id = type_of_cancer.type_of_cancer_id
      LEFT JOIN treatment ON cs.cancer_study_identifier = treatment.cancer_study_identifier
      LEFT JOIN sv ON sv.cancer_study_identifier = cs.cancer_study_identifier
      INNER JOIN sample_counts ON sample_counts.cancer_study_id = cs.cancer_study_id
      """;

  private static final String SUMMARY_METADATA_BASE_SQL =
      """
      WITH sample_counts AS (
          SELECT
              sample_list.cancer_study_id AS cancer_study_id,
              countIf(stable_id = concat(study.cancer_study_identifier, '_all')) AS allSampleCount
          FROM sample_list_list
          INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
          INNER JOIN cancer_study AS study ON sample_list.cancer_study_id = study.cancer_study_id
          GROUP BY sample_list.cancer_study_id
      )
      SELECT
          cs.cancer_study_id,
          cs.cancer_study_identifier,
          cs.type_of_cancer_id,
          cs.name,
          cs.description,
          cs.public,
          cs.pmid,
          cs.citation,
          cs.groups,
          cs.status,
          cs.import_date,
          sample_counts.allSampleCount,
          reference_genome.name
      FROM cancer_study AS cs
      INNER JOIN reference_genome ON reference_genome.reference_genome_id = cs.reference_genome_id
      INNER JOIN sample_counts ON sample_counts.cancer_study_id = cs.cancer_study_id
      INNER JOIN type_of_cancer ON cs.type_of_cancer_id = type_of_cancer.type_of_cancer_id
      """;

  private static final String RESOURCE_COUNTS_SQL =
      """
      SELECT
          rs.resource_id,
          rd.display_name,
          rd.description,
          rd.resource_type,
          rd.priority,
          rd.open_by_default,
          cs.cancer_study_identifier,
          rd.custom_metadata,
          COUNT(DISTINCT nullIf(s.internal_id, 0)) AS sampleCount,
          COUNT(DISTINCT p.internal_id) AS patientCount
      FROM (
          SELECT resource_id, cancer_study_id, sample_id
          FROM resource
          WHERE resource_scope = 'SAMPLE' AND sample_id IS NOT NULL
      ) AS rs
      INNER JOIN resource_definition AS rd
          ON rd.resource_id = rs.resource_id AND rd.cancer_study_id = rs.cancer_study_id
      INNER JOIN cancer_study AS cs ON cs.cancer_study_id = rs.cancer_study_id
      INNER JOIN sample AS s ON s.stable_id = rs.sample_id
      INNER JOIN patient AS p
          ON p.internal_id = s.patient_id AND p.cancer_study_id = rs.cancer_study_id
      GROUP BY
          rd.display_name, rd.description, rd.resource_type, rd.priority,
          rd.open_by_default, cs.cancer_study_identifier, rd.custom_metadata, rs.resource_id
      UNION ALL
      SELECT
          rp.resource_id,
          rd.display_name,
          rd.description,
          rd.resource_type,
          rd.priority,
          rd.open_by_default,
          cs.cancer_study_identifier,
          rd.custom_metadata,
          COUNT(DISTINCT nullIf(s.internal_id, 0)) AS sampleCount,
          COUNT(DISTINCT p.internal_id) AS patientCount
      FROM (
          SELECT resource_id, cancer_study_id, patient_id
          FROM resource
          WHERE resource_scope = 'PATIENT' AND patient_id IS NOT NULL
      ) AS rp
      INNER JOIN resource_definition AS rd
          ON rd.resource_id = rp.resource_id AND rd.cancer_study_id = rp.cancer_study_id
      INNER JOIN cancer_study AS cs ON cs.cancer_study_id = rp.cancer_study_id
      INNER JOIN patient AS p
          ON p.stable_id = rp.patient_id AND p.cancer_study_id = rp.cancer_study_id
      LEFT JOIN sample AS s ON s.patient_id = p.internal_id
      GROUP BY
          rd.display_name, rd.description, rd.resource_type, rd.priority,
          rd.open_by_default, cs.cancer_study_identifier, rd.custom_metadata, rp.resource_id
      ORDER BY 1 ASC
      SETTINGS use_query_cache = 1
      """;

  private final JdbcClient jdbcClient;

  public JdbcStudyRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<CancerStudyMetadata> getCancerStudiesMetadata(
      SortAndSearchCriteria sortAndSearchCriteria) {
    SortAndSearchCriteria criteria =
        sortAndSearchCriteria != null ? sortAndSearchCriteria : SortAndSearchCriteria.NONE;
    StringBuilder sql = new StringBuilder(DETAILED_METADATA_BASE_SQL);
    Map<String, Object> params = new LinkedHashMap<>();

    appendSearchWhereClause(sql, params, criteria);
    appendOrderByClause(sql, criteria);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(DETAILED_METADATA_ROW_MAPPER).list();
  }

  @Override
  public List<CancerStudyMetadata> getCancerStudiesMetadataSummary(
      SortAndSearchCriteria sortAndSearchCriteria) {
    SortAndSearchCriteria criteria =
        sortAndSearchCriteria != null ? sortAndSearchCriteria : SortAndSearchCriteria.NONE;
    StringBuilder sql = new StringBuilder(SUMMARY_METADATA_BASE_SQL);
    Map<String, Object> params = new LinkedHashMap<>();

    appendSearchWhereClause(sql, params, criteria);
    appendOrderByClause(sql, criteria);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(SUMMARY_METADATA_ROW_MAPPER).list();
  }

  @Override
  public Optional<CancerStudyMetadata> getCancerStudyMetadata(String studyId) {
    String sql =
        DETAILED_METADATA_BASE_SQL
            + " WHERE cs.cancer_study_identifier = :studyId SETTINGS use_query_cache = 1";
    return jdbcClient
        .sql(sql)
        .param("studyId", studyId)
        .query(DETAILED_METADATA_ROW_MAPPER)
        .optional();
  }

  @Override
  public boolean existsByStudyId(String studyId) {
    String sql =
        """
        SELECT 1
        FROM cancer_study
        WHERE cancer_study_identifier = :studyId
        LIMIT 1
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("studyId", studyId)
        .query((rs, rowNum) -> rs.getInt(1))
        .optional()
        .isPresent();
  }

  @Override
  public List<String> getFilteredStudyIds(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String filterPredicate =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);
    String sql =
        "SELECT DISTINCT cancer_study_identifier FROM sample_derived WHERE "
            + filterPredicate
            + " ORDER BY cancer_study_identifier ASC SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(STRING_ROW_MAPPER).list();
  }

  @Override
  public List<ResourceCount> getResourceCountsForAllStudies() {
    return jdbcClient.sql(RESOURCE_COUNTS_SQL).query(RESOURCE_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<CancerType> getAllCancerTypes() {
    String sql =
        """
        SELECT
            type_of_cancer_id,
            name,
            dedicated_color,
            short_name,
            parent
        FROM type_of_cancer
        ORDER BY type_of_cancer_id ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).query(CANCER_TYPE_ROW_MAPPER).list();
  }

  @Override
  public Map<String, StudyStatusRecord> getAllStudyStatuses() {
    String sql =
        """
        SELECT
            cancer_study_identifier,
            public,
            groups,
            status
        FROM cancer_study
        SETTINGS use_query_cache = 1
        """;
    List<StudyStatusRecord> rows = jdbcClient.sql(sql).query(STUDY_STATUS_ROW_MAPPER).list();
    Map<String, StudyStatusRecord> byStudyId = new LinkedHashMap<>(rows.size() * 2);
    for (StudyStatusRecord row : rows) {
      byStudyId.put(row.studyId(), row);
    }
    return Map.copyOf(byStudyId);
  }

  private static void appendSearchWhereClause(
      StringBuilder sql, Map<String, Object> params, SortAndSearchCriteria criteria) {
    if (!criteria.isSearchable()) {
      return;
    }
    String[] tokens = criteria.searchTerm().trim().split("\\s+");
    List<String> predicates = new ArrayList<>(tokens.length);
    for (int i = 0; i < tokens.length; i++) {
      String paramName = "term" + i;
      params.put(paramName, "%" + tokens[i] + "%");
      predicates.add(
          "("
              + "cs.name ILIKE :"
              + paramName
              + " OR cs.cancer_study_identifier ILIKE :"
              + paramName
              + " OR type_of_cancer.name ILIKE :"
              + paramName
              + " OR type_of_cancer.type_of_cancer_id ILIKE :"
              + paramName
              + ")");
    }
    sql.append(" WHERE ").append(String.join(" AND ", predicates));
  }

  private static void appendOrderByClause(StringBuilder sql, SortAndSearchCriteria criteria) {
    if (criteria.isSortable()) {
      String safeColumn = StudySortField.resolveSqlColumnOrDefault(criteria.sortField());
      sql.append(" ORDER BY ")
          .append(safeColumn)
          .append(' ')
          .append(criteria.normalizedDirection());
    } else if (criteria.isSearchable()) {
      sql.append(" ORDER BY cs.name ASC");
    } else {
      sql.append(" ORDER BY cs.cancer_study_identifier ASC");
    }
  }
}
