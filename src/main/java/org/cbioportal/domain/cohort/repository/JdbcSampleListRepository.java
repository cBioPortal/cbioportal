package org.cbioportal.domain.cohort.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.cohort.CohortSortField;
import org.cbioportal.domain.cohort.SampleList;
import org.cbioportal.domain.cohort.SampleListCategory;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSampleListRepository implements SampleListRepository {

  private static final RowMapper<SampleList> ID_ROW_MAPPER =
      (rs, rowNum) ->
          SampleList.idOnly(
              rs.getInt(1), // 1: sample_list.list_id
              rs.getString(2) // 2: sample_list.stable_id
              );

  private static final RowMapper<SampleList> SUMMARY_ROW_MAPPER =
      (rs, rowNum) ->
          new SampleList(
              rs.getInt(1), // 1: sample_list.list_id
              rs.getString(2), // 2: sample_list.stable_id
              rs.getInt(3), // 3: sample_list.cancer_study_id
              rs.getString(4), // 4: cancer_study.cancer_study_identifier
              SampleListCategory.fromString(rs.getString(5)), // 5: sample_list.category
              rs.getString(6), // 6: sample_list.name
              rs.getString(7), // 7: sample_list.description
              List.of(),
              null);

  private static final RowMapper<SampleList> DETAILED_ROW_MAPPER =
      (rs, rowNum) -> {
        Timestamp importTs = rs.getTimestamp(16); // 16: cancer_study.import_date
        CancerStudyMetadata studyMeta =
            CancerStudyMetadata.summary(
                rs.getInt(3), // 3: cancer_study_id
                rs.getString(4), // 4: cancer_study_identifier
                rs.getString(8), // 8: cancer_study.type_of_cancer_id
                rs.getString(9), // 9: cancer_study.name
                rs.getString(10), // 10: cancer_study.description
                rs.getBoolean(11), // 11: cancer_study.public
                rs.getString(12), // 12: cancer_study.pmid
                rs.getString(13), // 13: cancer_study.citation
                rs.getString(14), // 14: cancer_study.groups
                rs.getInt(15), // 15: cancer_study.status
                importTs != null ? new Date(importTs.getTime()) : null,
                0,
                rs.getString(17) // 17: reference_genome.name
                );

        return new SampleList(
            rs.getInt(1), // 1: sample_list.list_id
            rs.getString(2), // 2: sample_list.stable_id
            rs.getInt(3), // 3: sample_list.cancer_study_id
            rs.getString(4), // 4: cancer_study.cancer_study_identifier
            SampleListCategory.fromString(rs.getString(5)), // 5: sample_list.category
            rs.getString(6), // 6: sample_list.name
            rs.getString(7), // 7: sample_list.description
            List.of(),
            studyMeta);
      };

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);
  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final String SELECT_ID_SQL =
      """
      SELECT
          sample_list.list_id,
          sample_list.stable_id
      FROM sample_list
      INNER JOIN cancer_study ON sample_list.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private static final String SELECT_SUMMARY_SQL =
      """
      SELECT
          sample_list.list_id,
          sample_list.stable_id,
          sample_list.cancer_study_id,
          cancer_study.cancer_study_identifier,
          sample_list.category,
          sample_list.name,
          sample_list.description
      FROM sample_list
      INNER JOIN cancer_study ON sample_list.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private static final String SELECT_DETAILED_SQL =
      """
      SELECT
          sample_list.list_id,
          sample_list.stable_id,
          sample_list.cancer_study_id,
          cancer_study.cancer_study_identifier,
          sample_list.category,
          sample_list.name,
          sample_list.description,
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
      FROM sample_list
      INNER JOIN cancer_study ON sample_list.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcSampleListRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<SampleList> getAllSampleLists(
      Collection<String> studyIds,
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

    if (studyIds != null) {
      sql.append(" WHERE cancer_study.cancer_study_identifier IN (:studyIds)");
      params.put("studyIds", studyIds);
    }

    if (sortBy != null && !sortBy.isBlank() && projection != ProjectionType.ID) {
      String safeCol = CohortSortField.resolveSampleListSortColumn(sortBy);
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY sample_list.stable_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    List<SampleList> sampleLists =
        jdbcClient.sql(sql.toString()).params(params).query(rowMapper(projection)).list();
    return attachSampleIdsIfDetailed(sampleLists, projection);
  }

  @Override
  public CountMeta getMetaSampleLists(String studyId) {
    if (studyId == null || studyId.isBlank()) {
      String sql = "SELECT COUNT(*) FROM sample_list SETTINGS use_query_cache = 1";
      return jdbcClient.sql(sql).query(COUNT_META_ROW_MAPPER).single();
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM sample_list
        INNER JOIN cancer_study ON sample_list.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public Optional<SampleList> getSampleList(String sampleListId, ProjectionType projection) {
    String sql =
        selectClause(projection)
            + " WHERE sample_list.stable_id = :sampleListId LIMIT 1 SETTINGS use_query_cache = 1";
    Optional<SampleList> result =
        jdbcClient
            .sql(sql)
            .param("sampleListId", sampleListId)
            .query(rowMapper(projection))
            .optional();
    if (result.isPresent() && projection == ProjectionType.DETAILED) {
      List<String> sampleIds = getAllSampleIdsInSampleList(sampleListId);
      return Optional.of(result.get().withSampleIds(sampleIds));
    }
    return result;
  }

  @Override
  public List<SampleList> getSampleLists(
      Collection<String> sampleListIds, ProjectionType projection) {
    if (sampleListIds == null || sampleListIds.isEmpty()) {
      return List.of();
    }
    String sql =
        selectClause(projection)
            + " WHERE sample_list.stable_id IN (:sampleListIds)"
            + " ORDER BY sample_list.stable_id ASC SETTINGS use_query_cache = 1";
    List<SampleList> sampleLists =
        jdbcClient
            .sql(sql)
            .param("sampleListIds", sampleListIds)
            .query(rowMapper(projection))
            .list();
    return attachSampleIdsIfDetailed(sampleLists, projection);
  }

  @Override
  public List<String> getAllSampleIdsInSampleList(String sampleListId) {
    String sql =
        """
        SELECT sample.stable_id
        FROM sample_list_list
        INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
        INNER JOIN sample ON sample_list_list.sample_id = sample.internal_id
        WHERE sample_list.stable_id = :sampleListId
        ORDER BY sample.stable_id ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("sampleListId", sampleListId).query(STRING_ROW_MAPPER).list();
  }

  @Override
  public Map<Integer, List<String>> getSampleIdsByListIds(Collection<Integer> listIds) {
    if (listIds == null || listIds.isEmpty()) {
      return Map.of();
    }
    String sql =
        """
        SELECT
            sample_list_list.list_id,
            sample.stable_id
        FROM sample_list_list
        INNER JOIN sample ON sample_list_list.sample_id = sample.internal_id
        WHERE sample_list_list.list_id IN (:listIds)
        ORDER BY sample_list_list.list_id ASC, sample.stable_id ASC
        SETTINGS use_query_cache = 1
        """;
    Map<Integer, List<String>> byListId = new LinkedHashMap<>();
    jdbcClient
        .sql(sql)
        .param("listIds", listIds)
        .query(
            (rs, rowNum) -> {
              int listId = rs.getInt(1); // 1: sample_list_list.list_id
              String sampleId = rs.getString(2); // 2: sample.stable_id
              byListId.computeIfAbsent(listId, k -> new ArrayList<>()).add(sampleId);
              return null;
            })
        .list();
    return byListId;
  }

  private List<SampleList> attachSampleIdsIfDetailed(
      List<SampleList> sampleLists, ProjectionType projection) {
    if (projection != ProjectionType.DETAILED || sampleLists.isEmpty()) {
      return sampleLists;
    }
    List<Integer> listIds = sampleLists.stream().map(SampleList::listId).toList();
    Map<Integer, List<String>> sampleIdsByListId = getSampleIdsByListIds(listIds);
    return sampleLists.stream()
        .map(sl -> sl.withSampleIds(sampleIdsByListId.getOrDefault(sl.listId(), List.of())))
        .toList();
  }

  private static String selectClause(ProjectionType projection) {
    return switch (projection) {
      case ID -> SELECT_ID_SQL;
      case DETAILED -> SELECT_DETAILED_SQL;
      case SUMMARY, META -> SELECT_SUMMARY_SQL;
    };
  }

  private static RowMapper<SampleList> rowMapper(ProjectionType projection) {
    return switch (projection) {
      case ID -> ID_ROW_MAPPER;
      case DETAILED -> DETAILED_ROW_MAPPER;
      case SUMMARY, META -> SUMMARY_ROW_MAPPER;
    };
  }
}
