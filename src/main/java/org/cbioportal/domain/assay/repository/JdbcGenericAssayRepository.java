package org.cbioportal.domain.assay.repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.assay.GenericAssayDataCount;
import org.cbioportal.domain.assay.GenericAssayDataCountItem;
import org.cbioportal.domain.assay.GenericAssayMeta;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.profile.AlterationType;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.profile.ProfileDatatype;
import org.cbioportal.domain.studyview.GenericAssayDataBinFilter;
import org.cbioportal.domain.studyview.GenericAssayDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcGenericAssayRepository implements GenericAssayRepository {

  private static Map<String, String> extractStringMap(Object rawColumnValue) {
    if (rawColumnValue instanceof Map<?, ?> rawMap && !rawMap.isEmpty()) {
      Map<String, String> converted = new LinkedHashMap<>(rawMap.size());
      for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
        if (entry.getKey() != null) {
          converted.put(
              entry.getKey().toString(),
              entry.getValue() != null ? entry.getValue().toString() : "");
        }
      }
      return Collections.unmodifiableMap(converted);
    }
    return Map.of();
  }

  private static final RowMapper<MolecularProfile> PROFILE_SUMMARY_ROW_MAPPER =
      (rs, rowNum) -> {
        double rawPivot = rs.getDouble(10); // 10: pivot_threshold
        Double pivotThreshold = rs.wasNull() ? null : rawPivot;
        return new MolecularProfile(
            rs.getInt(1), // 1: genetic_profile_id
            rs.getString(2), // 2: stable_id
            rs.getInt(3), // 3: cancer_study_id
            rs.getString(4), // 4: cancer_study_identifier
            AlterationType.fromString(rs.getString(5)), // 5: genetic_alteration_type
            ProfileDatatype.fromString(rs.getString(6)), // 6: datatype
            rs.getString(7), // 7: name
            rs.getString(8), // 8: description
            rs.getBoolean(9), // 9: show_profile_in_analysis_tab
            pivotThreshold,
            rs.getInt(11), // 11: sort_order
            rs.getString(12), // 12: generic_assay_type
            rs.getBoolean(13), // 13: patient_level
            null);
      };

  private static final RowMapper<MolecularProfile> FILTERED_PROFILE_ROW_MAPPER =
      (rs, rowNum) ->
          new MolecularProfile(
              0,
              rs.getString(1), // 1: gp.stable_id
              0,
              rs.getString(3), // 3: cancer_study.cancer_study_identifier
              null,
              ProfileDatatype.fromString(rs.getString(2)), // 2: gp.datatype
              null,
              null,
              false,
              null,
              0,
              null,
              false,
              null);

  private static final RowMapper<ClinicalDataCount> BIN_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalDataCount(
              rs.getString(1), // 1: attributeId
              rs.getString(2), // 2: value
              rs.getInt(3) // 3: count
              );

  private static final RowMapper<GenericAssayMeta> ASSAY_META_ROW_MAPPER =
      (rs, rowNum) ->
          new GenericAssayMeta(
              rs.getString(1), // 1: entity_stable_id
              rs.getString(2), // 2: entity_type
              extractStringMap(rs.getObject(3)) // 3: properties (Map(String, String))
              );

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private record FlatAssayCountRow(String stableId, String value, int count) {}

  private static final RowMapper<FlatAssayCountRow> FLAT_ASSAY_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new FlatAssayCountRow(
              rs.getString(1), // 1: stableId
              rs.getString(2), // 2: value
              rs.getInt(3) // 3: count
              );

  private final JdbcClient jdbcClient;

  public JdbcGenericAssayRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<MolecularProfile> getGenericAssayProfiles() {
    String sql =
        """
        SELECT
            genetic_profile.genetic_profile_id,
            genetic_profile.stable_id,
            genetic_profile.cancer_study_id,
            cancer_study.cancer_study_identifier,
            genetic_profile.genetic_alteration_type,
            genetic_profile.datatype,
            genetic_profile.name,
            genetic_profile.description,
            genetic_profile.show_profile_in_analysis_tab,
            genetic_profile.pivot_threshold,
            genetic_profile.sort_order,
            genetic_profile.generic_assay_type,
            genetic_profile.patient_level
        FROM genetic_profile
        INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
        INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
        WHERE genetic_profile.genetic_alteration_type = 'GENERIC_ASSAY'
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).query(PROFILE_SUMMARY_ROW_MAPPER).list();
  }

  @Override
  public List<MolecularProfile> getFilteredMolecularProfilesByAlterationType(
      StudyViewFilterContext studyViewFilterContext, String alterationType) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("alterationType", alterationType);
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    String sql =
        "WITH unique_study_ids AS ("
            + "SELECT DISTINCT cancer_study_identifier FROM sample_derived WHERE "
            + sampleFilter
            + ") SELECT gp.stable_id, gp.datatype, cancer_study.cancer_study_identifier "
            + "FROM genetic_profile AS gp "
            + "INNER JOIN cancer_study ON gp.cancer_study_id = cancer_study.cancer_study_id "
            + "WHERE gp.genetic_alteration_type = :alterationType "
            + "AND gp.datatype != 'CONTINUOUS' "
            + "AND cancer_study.cancer_study_identifier IN (unique_study_ids) "
            + "SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query(FILTERED_PROFILE_ROW_MAPPER).list();
  }

  @Override
  public List<ClinicalDataCount> getGenericAssayDataBinCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataBinFilter> genericAssayDataBinFilters) {
    if (genericAssayDataBinFilters == null || genericAssayDataBinFilters.isEmpty()) {
      return List.of();
    }
    String profileType = genericAssayDataBinFilters.getFirst().profileType();
    String firstStableId = genericAssayDataBinFilters.getFirst().stableId();
    List<String> entityStableIds =
        genericAssayDataBinFilters.stream()
            .map(GenericAssayDataBinFilter::stableId)
            .distinct()
            .toList();

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("ga_profileType", profileType);
    params.put("ga_firstStableId", firstStableId);
    params.put("ga_entityStableIds", entityStableIds);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    String profileLevelCte = buildProfileLevelCte(studyViewFilterContext, profileType, params);
    String normValue = StudyViewFilterSqlBuilder.normalizeAttributeValueSql("value");

    String sql =
        "WITH "
            + profileLevelCte
            + ", generic_assay_query AS ("
            + "SELECT concat(entity_stable_id, profile_type) AS attributeId, "
            + normValue
            + " AS value, "
            + "cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "count(DISTINCT patient_unique_id), count(DISTINCT sample_unique_id)) AS Int32) AS count "
            + "FROM generic_assay_data_derived WHERE "
            + normValue
            + " != 'NA' AND profile_type = :ga_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND entity_stable_id IN (:ga_entityStableIds) "
            + "GROUP BY entity_stable_id, profile_type, value"
            + "), generic_assay_sum AS ("
            + "SELECT attributeId, sum(count) AS generic_assay_count FROM generic_assay_query GROUP BY attributeId"
            + "), total_count AS ("
            + "SELECT cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "(SELECT count(DISTINCT patient_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ")), "
            + "(SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + "))) AS Int32) AS total"
            + ") SELECT attributeId, value, count FROM generic_assay_query "
            + "UNION ALL SELECT coalesce((SELECT attributeId FROM generic_assay_sum LIMIT 1), concat(:ga_firstStableId, :ga_profileType)) AS attributeId, "
            + "'NA' AS value, "
            + "cast(coalesce((SELECT total FROM total_count LIMIT 1), 0) - coalesce((SELECT generic_assay_count FROM generic_assay_sum LIMIT 1), 0) AS Int32) AS count "
            + "SETTINGS use_query_cache = 1";

    return jdbcClient.sql(sql).params(params).query(BIN_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<GenericAssayDataCountItem> getGenericAssayDataCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataFilter> genericAssayDataFilters) {
    if (genericAssayDataFilters == null || genericAssayDataFilters.isEmpty()) {
      return List.of();
    }
    String profileType = genericAssayDataFilters.getFirst().profileType();
    String firstStableId = genericAssayDataFilters.getFirst().stableId();
    List<String> entityStableIds =
        genericAssayDataFilters.stream().map(GenericAssayDataFilter::stableId).distinct().toList();

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("ga_profileType", profileType);
    params.put("ga_firstStableId", firstStableId);
    params.put("ga_entityStableIds", entityStableIds);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    String profileLevelCte = buildProfileLevelCte(studyViewFilterContext, profileType, params);
    String normValue = StudyViewFilterSqlBuilder.normalizeAttributeValueSql("value");

    String sql =
        "WITH "
            + profileLevelCte
            + ", generic_assay_query AS ("
            + "SELECT entity_stable_id AS stableId, value, "
            + "cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "count(DISTINCT patient_unique_id), count(DISTINCT sample_unique_id)) AS Int32) AS count "
            + "FROM generic_assay_data_derived WHERE "
            + normValue
            + " != 'NA' AND profile_type = :ga_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND entity_stable_id IN (:ga_entityStableIds) "
            + "GROUP BY entity_stable_id, value"
            + "), generic_assay_data_sum AS ("
            + "SELECT stableId, sum(count) AS gad_count FROM generic_assay_query GROUP BY stableId"
            + "), total_count AS ("
            + "SELECT cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "(SELECT count(DISTINCT patient_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ")), "
            + "(SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + "))) AS Int32) AS total"
            + ") SELECT stableId, value, count FROM generic_assay_query "
            + "UNION ALL SELECT coalesce((SELECT stableId FROM generic_assay_data_sum LIMIT 1), :ga_firstStableId) AS stableId, "
            + "'NA' AS value, "
            + "cast(coalesce((SELECT total FROM total_count LIMIT 1), 0) - coalesce((SELECT gad_count FROM generic_assay_data_sum LIMIT 1), 0) AS Int32) AS count "
            + "SETTINGS use_query_cache = 1";

    List<FlatAssayCountRow> rows =
        jdbcClient.sql(sql).params(params).query(FLAT_ASSAY_COUNT_ROW_MAPPER).list();
    return groupAssayCountsByStableId(rows);
  }

  @Override
  public List<GenericAssayDataCountItem> getGenericAssayDataCountsByProfileType(
      StudyViewFilterContext studyViewFilterContext, String profileType) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("ga_profileType", profileType);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    String profileLevelCte = buildProfileLevelCte(studyViewFilterContext, profileType, params);
    String normValue = StudyViewFilterSqlBuilder.normalizeAttributeValueSql("value");

    String sql =
        "WITH "
            + profileLevelCte
            + ", generic_assay_query AS ("
            + "SELECT entity_stable_id AS stableId, value, "
            + "cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "count(DISTINCT patient_unique_id), count(DISTINCT sample_unique_id)) AS Int32) AS count "
            + "FROM generic_assay_data_derived WHERE "
            + normValue
            + " != 'NA' AND profile_type = :ga_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ") GROUP BY entity_stable_id, value"
            + "), generic_assay_entities AS ("
            + "SELECT DISTINCT entity_stable_id AS stableId FROM generic_assay_data_derived "
            + "WHERE profile_type = :ga_profileType AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ")"
            + "), generic_assay_data_sum AS ("
            + "SELECT stableId, sum(count) AS gad_count FROM generic_assay_query GROUP BY stableId"
            + "), total_count AS ("
            + "SELECT cast(multiIf((SELECT is_patient_level FROM profile_level LIMIT 1), "
            + "count(DISTINCT patient_unique_id), count(DISTINCT sample_unique_id)) AS Int32) AS total "
            + "FROM generic_assay_data_derived WHERE profile_type = :ga_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ")"
            + "), na_counts AS ("
            + "SELECT generic_assay_entities.stableId AS stableId, 'NA' AS value, "
            + "cast(total_count.total - coalesce(generic_assay_data_sum.gad_count, 0) AS Int32) AS count "
            + "FROM generic_assay_entities CROSS JOIN total_count "
            + "LEFT JOIN generic_assay_data_sum ON generic_assay_data_sum.stableId = generic_assay_entities.stableId"
            + ") SELECT stableId, value, count FROM generic_assay_query "
            + "UNION ALL SELECT stableId, value, count FROM na_counts WHERE count > 0 "
            + "ORDER BY toUInt32OrZero(extract(stableId, '^[0-9]+')) ASC, stableId ASC, value ASC "
            + "SETTINGS use_query_cache = 1";

    List<FlatAssayCountRow> rows =
        jdbcClient.sql(sql).params(params).query(FLAT_ASSAY_COUNT_ROW_MAPPER).list();
    return groupAssayCountsByStableId(rows);
  }

  @Override
  public List<String> getGenericAssayStableIdsByProfileIds(List<String> molecularProfileIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return List.of();
    }
    String sql =
        """
        SELECT DISTINCT entity_stable_id
        FROM generic_assay_profile_entity_derived
        WHERE profile_stable_id IN (:profileIds)
        ORDER BY toUInt32OrZero(extract(entity_stable_id, '^[0-9]+')) ASC, entity_stable_id ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("profileIds", molecularProfileIds)
        .query(STRING_ROW_MAPPER)
        .list();
  }

  @Override
  public List<GenericAssayMeta> getGenericAssayMetaByStableIds(
      List<String> stableIds, String searchTerm, Integer pageSize, Integer offset) {
    if (stableIds == null || stableIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                entity_stable_id,
                entity_type,
                properties
            FROM generic_assay_meta_derived
            WHERE entity_stable_id IN (:stableIds)
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("stableIds", stableIds);
    appendSearchPredicate(sql, params, "", searchTerm);
    sql.append(
        " ORDER BY toUInt32OrZero(extract(entity_stable_id, '^[0-9]+')) ASC, entity_stable_id ASC");
    if (pageSize != null && offset != null) {
      sql.append(" LIMIT :pageSize OFFSET :offset");
      params.put("pageSize", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(ASSAY_META_ROW_MAPPER).list();
  }

  @Override
  public int countGenericAssayMetaByStableIds(List<String> stableIds, String searchTerm) {
    if (stableIds == null || stableIds.isEmpty()) {
      return 0;
    }
    StringBuilder sql =
        new StringBuilder(
            "SELECT count() FROM generic_assay_meta_derived WHERE entity_stable_id IN (:stableIds)");
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("stableIds", stableIds);
    appendSearchPredicate(sql, params, "", searchTerm);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getInt(1))
        .single();
  }

  @Override
  public List<GenericAssayMeta> getGenericAssayMetaByProfileIds(
      List<String> profileIds,
      List<String> stableIds,
      String searchTerm,
      Integer pageSize,
      Integer offset) {
    if (profileIds == null || profileIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                gam.entity_stable_id,
                gam.entity_type,
                gam.properties
            FROM generic_assay_meta_derived AS gam
            WHERE gam.entity_stable_id IN (
                SELECT DISTINCT entity_stable_id
                FROM generic_assay_profile_entity_derived
                WHERE profile_stable_id IN (:profileIds)
            )
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("profileIds", profileIds);
    if (stableIds != null && !stableIds.isEmpty()) {
      params.put("stableIds", stableIds);
      sql.append(" AND gam.entity_stable_id IN (:stableIds)");
    }
    appendSearchPredicate(sql, params, "gam.", searchTerm);
    sql.append(
        " ORDER BY toUInt32OrZero(extract(gam.entity_stable_id, '^[0-9]+')) ASC, gam.entity_stable_id ASC");
    if (pageSize != null && offset != null) {
      sql.append(" LIMIT :pageSize OFFSET :offset");
      params.put("pageSize", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(ASSAY_META_ROW_MAPPER).list();
  }

  @Override
  public int countGenericAssayMetaByProfileIds(
      List<String> profileIds, List<String> stableIds, String searchTerm) {
    if (profileIds == null || profileIds.isEmpty()) {
      return 0;
    }
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count()
            FROM generic_assay_meta_derived AS gam
            WHERE gam.entity_stable_id IN (
                SELECT DISTINCT entity_stable_id
                FROM generic_assay_profile_entity_derived
                WHERE profile_stable_id IN (:profileIds)
            )
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("profileIds", profileIds);
    if (stableIds != null && !stableIds.isEmpty()) {
      params.put("stableIds", stableIds);
      sql.append(" AND gam.entity_stable_id IN (:stableIds)");
    }
    appendSearchPredicate(sql, params, "gam.", searchTerm);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getInt(1))
        .single();
  }

  private static String buildProfileLevelCte(
      StudyViewFilterContext ctx, String profileType, Map<String, Object> params) {
    StringBuilder cte =
        new StringBuilder(
            "profile_level AS (SELECT count() > 0 AS is_patient_level FROM genetic_profile "
                + "WHERE patient_level = 1 AND endsWith(stable_id, concat('_', :ga_profileType))");
    List<String> studies = ctx.effectiveStudyIds();
    if (!studies.isEmpty()) {
      List<String> qualifiedProfileIds = studies.stream().map(s -> s + "_" + profileType).toList();
      params.put("ga_qualifiedProfileIds", qualifiedProfileIds);
      cte.append(" AND stable_id IN (:ga_qualifiedProfileIds)");
    }
    cte.append(")");
    return cte.toString();
  }

  private static void appendSearchPredicate(
      StringBuilder sql, Map<String, Object> params, String alias, String searchTerm) {
    if (searchTerm != null && !searchTerm.isBlank()) {
      params.put("searchPattern", "%" + searchTerm.trim() + "%");
      sql.append(" AND (")
          .append(alias)
          .append("entity_stable_id ILIKE :searchPattern OR ifNull(")
          .append(alias)
          .append("properties['NAME'], '') ILIKE :searchPattern OR ifNull(")
          .append(alias)
          .append("properties['DESCRIPTION'], '') ILIKE :searchPattern)");
    }
  }

  private static List<GenericAssayDataCountItem> groupAssayCountsByStableId(
      List<FlatAssayCountRow> rows) {
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<String, List<GenericAssayDataCount>> grouped = new LinkedHashMap<>();
    for (FlatAssayCountRow row : rows) {
      grouped
          .computeIfAbsent(row.stableId(), k -> new ArrayList<>())
          .add(new GenericAssayDataCount(row.value(), row.count()));
    }
    List<GenericAssayDataCountItem> result = new ArrayList<>(grouped.size());
    for (Map.Entry<String, List<GenericAssayDataCount>> entry : grouped.entrySet()) {
      result.add(new GenericAssayDataCountItem(entry.getKey(), List.copyOf(entry.getValue())));
    }
    return List.copyOf(result);
  }
}
