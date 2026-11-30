package org.cbioportal.domain.genomic.count.repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.genomic.count.GenomicDataCount;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.studyview.GenomicDataBinFilter;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcGenomicDataRepository implements GenomicDataRepository {

  private static final RowMapper<GenomicDataCount> PROFILE_SAMPLE_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          GenomicDataCount.simple(
              rs.getString(1), // 1: value (profile suffix)
              rs.getString(2), // 2: label (genetic_profile.name)
              rs.getInt(3) // 3: count
              );

  private static final RowMapper<ClinicalDataCount> BIN_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalDataCount(
              rs.getString(1), // 1: attributeId
              rs.getString(2), // 2: value
              rs.getInt(3) // 3: count
              );

  private record FlatGenomicCountRow(
      String hugoGeneSymbol,
      String profileType,
      String label,
      String value,
      int count,
      int uniqueCount,
      List<String> sampleIds) {}

  private static final RowMapper<FlatGenomicCountRow> FLAT_CNA_COUNT_ROW_MAPPER =
      (rs, rowNum) -> {
        int count = rs.getInt(5); // 5: count
        return new FlatGenomicCountRow(
            rs.getString(1), // 1: hugoGeneSymbol
            rs.getString(2), // 2: profileType
            rs.getString(3), // 3: label
            rs.getString(4), // 4: value
            count,
            count,
            List.of());
      };

  private static final RowMapper<FlatGenomicCountRow> FLAT_MUTATION_TYPE_ROW_MAPPER =
      (rs, rowNum) ->
          new FlatGenomicCountRow(
              rs.getString(1), // 1: hugoGeneSymbol
              rs.getString(2), // 2: profileType
              rs.getString(3), // 3: label
              rs.getString(4), // 4: value
              rs.getInt(5), // 5: count
              rs.getInt(6), // 6: uniqueCount
              parseSampleIdsCsv(rs.getString(7)) // 7: sampleIdsStr
              );

  private final JdbcClient jdbcClient;

  public JdbcGenomicDataRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<GenomicDataCount> getMolecularProfileSampleCounts(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_derived.sample_unique_id", studyViewFilterContext, params);

    String sql =
        "SELECT replaceOne(genetic_profile.stable_id, concat(sample_derived.cancer_study_identifier, '_'), '') AS value, "
            + "genetic_profile.name AS label, "
            + "cast(count(sample_profile.genetic_profile_id) AS Int32) AS count "
            + "FROM sample_profile "
            + "LEFT JOIN sample_derived ON sample_profile.sample_id = sample_derived.internal_id "
            + "LEFT JOIN genetic_profile ON sample_profile.genetic_profile_id = genetic_profile.genetic_profile_id "
            + "WHERE "
            + sampleFilter
            + " GROUP BY genetic_profile.stable_id, genetic_profile.name, sample_derived.cancer_study_identifier "
            + "SETTINGS use_query_cache = 1";

    return jdbcClient.sql(sql).params(params).query(PROFILE_SAMPLE_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<ClinicalDataCount> getGenomicDataBinCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataBinFilter> genomicDataBinFilters) {
    if (genomicDataBinFilters == null || genomicDataBinFilters.isEmpty()) {
      return List.of();
    }
    String profileType = genomicDataBinFilters.getFirst().profileType();
    String firstHugo = genomicDataBinFilters.getFirst().hugoGeneSymbol();
    List<String> hugoSymbols =
        genomicDataBinFilters.stream()
            .map(GenomicDataBinFilter::hugoGeneSymbol)
            .distinct()
            .toList();

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("gd_profileType", profileType);
    params.put("gd_firstHugo", firstHugo);
    params.put("gd_hugoSymbols", hugoSymbols);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    String normValue = StudyViewFilterSqlBuilder.normalizeAttributeValueSql("alteration_value");

    String sql =
        "WITH genomic_numerical_query AS ("
            + "SELECT concat(hugo_gene_symbol, profile_type) AS attributeId, "
            + normValue
            + " AS value, "
            + "cast(count(alteration_value) AS Int32) AS count "
            + "FROM genetic_alteration_derived WHERE "
            + normValue
            + " != 'NA' AND profile_type = :gd_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND hugo_gene_symbol IN (:gd_hugoSymbols) "
            + "GROUP BY hugo_gene_symbol, profile_type, value"
            + "), genomic_numerical_sum AS ("
            + "SELECT attributeId, sum(count) AS genomic_numerical_count FROM genomic_numerical_query GROUP BY attributeId"
            + ") SELECT attributeId, value, count FROM genomic_numerical_query "
            + "UNION ALL SELECT coalesce((SELECT attributeId FROM genomic_numerical_sum LIMIT 1), concat(:gd_firstHugo, :gd_profileType)) AS attributeId, "
            + "'NA' AS value, "
            + "cast(((SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ")) - coalesce((SELECT genomic_numerical_count FROM genomic_numerical_sum LIMIT 1), 0)) AS Int32) AS count "
            + "SETTINGS use_query_cache = 1";

    return jdbcClient.sql(sql).params(params).query(BIN_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<GenomicDataCountItem> getCNACounts(
      StudyViewFilterContext studyViewFilterContext, List<GenomicDataFilter> genomicDataFilters) {
    if (genomicDataFilters == null || genomicDataFilters.isEmpty()) {
      return List.of();
    }
    String profileType = genomicDataFilters.getFirst().profileType();
    String firstHugo = genomicDataFilters.getFirst().hugoGeneSymbol();
    List<String> hugoSymbols =
        genomicDataFilters.stream().map(GenomicDataFilter::hugoGeneSymbol).distinct().toList();

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("gd_profileType", profileType);
    params.put("gd_firstHugo", firstHugo);
    params.put("gd_hugoSymbols", hugoSymbols);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    String normValue = StudyViewFilterSqlBuilder.normalizeAttributeValueSql("alteration_value");

    String sql =
        "WITH cna_count_query AS ("
            + "SELECT hugo_gene_symbol AS hugoGeneSymbol, :gd_profileType AS profileType, "
            + "multiIf(alteration_value = '2', 'Amplified', alteration_value = '1', 'Gained', "
            + "alteration_value = '0', 'Diploid', alteration_value = '-1', 'Heterozygously deleted', "
            + "alteration_value = '-2', 'Homozygously deleted', 'NA') AS label, "
            + "toString(alteration_value) AS value, "
            + "cast(count(*) AS Int32) AS count "
            + "FROM genetic_alteration_derived WHERE "
            + normValue
            + " != 'NA' AND profile_type = :gd_profileType "
            + "AND sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND hugo_gene_symbol IN (:gd_hugoSymbols) "
            + "GROUP BY hugo_gene_symbol, alteration_value"
            + "), cna_sum AS ("
            + "SELECT hugoGeneSymbol, sum(count) AS cna_count FROM cna_count_query GROUP BY hugoGeneSymbol"
            + ") SELECT hugoGeneSymbol, profileType, label, value, count FROM cna_count_query "
            + "UNION ALL SELECT coalesce((SELECT hugoGeneSymbol FROM cna_sum LIMIT 1), :gd_firstHugo) AS hugoGeneSymbol, "
            + ":gd_profileType AS profileType, 'NA' AS label, 'NA' AS value, "
            + "cast(((SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ")) - coalesce((SELECT cna_count FROM cna_sum LIMIT 1), 0)) AS Int32) AS count "
            + "SETTINGS use_query_cache = 1";

    List<FlatGenomicCountRow> rows =
        jdbcClient.sql(sql).params(params).query(FLAT_CNA_COUNT_ROW_MAPPER).list();
    return groupRowsByGeneAndProfile(rows);
  }

  @Override
  public Map<String, Integer> getMutationCounts(
      StudyViewFilterContext studyViewFilterContext, GenomicDataFilter mutationFilter) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("gd_hugoGeneSymbol", mutationFilter.hugoGeneSymbol());
    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);

    String sql =
        "WITH profiled_count AS ("
            + "SELECT count(DISTINCT sgp.sample_unique_id) "
            + "FROM sample_to_gene_panel_derived AS sgp "
            + "INNER JOIN gene_panel_to_gene_derived AS gpg ON sgp.gene_panel_id = gpg.gene_panel_id "
            + "WHERE sgp.sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND gpg.gene = :gd_hugoGeneSymbol AND sgp.alteration_type = 'MUTATION_EXTENDED'"
            + "), mutated_count AS ("
            + "SELECT count(DISTINCT sample_unique_id) FROM genomic_event_derived "
            + "WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ") AND hugo_gene_symbol = :gd_hugoGeneSymbol AND variant_type = 'mutation'"
            + ") SELECT "
            + "cast((SELECT * FROM mutated_count) AS Int32) AS mutatedCount, "
            + "cast(((SELECT * FROM profiled_count) - (SELECT * FROM mutated_count)) AS Int32) AS notMutatedCount, "
            + "cast(((SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
            + sampleCohortSubquery
            + ")) - (SELECT * FROM profiled_count)) AS Int32) AS notProfiledCount "
            + "SETTINGS use_query_cache = 1";

    return jdbcClient
        .sql(sql)
        .params(params)
        .query(
            (rs, rowNum) -> {
              Map<String, Integer> counts = new LinkedHashMap<>(3);
              counts.put("mutatedCount", rs.getInt(1)); // 1: mutatedCount
              counts.put("notMutatedCount", rs.getInt(2)); // 2: notMutatedCount
              counts.put("notProfiledCount", rs.getInt(3)); // 3: notProfiledCount
              return Map.copyOf(counts);
            })
        .single();
  }

  @Override
  public List<GenomicDataCountItem> getMutationCountsByType(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataFilter> genomicDataFilters,
      boolean includeSampleIds,
      String hugoGeneSymbol) {
    if (genomicDataFilters == null || genomicDataFilters.isEmpty()) {
      return List.of();
    }
    Map<String, Object> params = new LinkedHashMap<>();
    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);

    StringBuilder sql = new StringBuilder("WITH ");
    if (includeSampleIds) {
      List<String> studyIds = studyViewFilterContext.effectiveStudyIds();
      params.put("gd_studyIds", studyIds);
      params.put("gd_hugoGeneSymbol", hugoGeneSymbol);
      sql.append(
          "all_samples AS (SELECT sample_unique_id FROM sample_derived WHERE cancer_study_identifier IN (:gd_studyIds)), ");
    }

    sql.append(
            "mutated_samples AS (SELECT sample_unique_id, hugo_gene_symbol, mutation_type "
                + "FROM genomic_event_derived WHERE sample_unique_id IN (")
        .append(sampleCohortSubquery)
        .append(") AND variant_type = 'mutation' ");

    if (includeSampleIds) {
      sql.append("AND hugo_gene_symbol = :gd_hugoGeneSymbol)");
      sql.append(
              ", profiled_samples AS (SELECT DISTINCT sgp.sample_unique_id "
                  + "FROM sample_to_gene_panel_derived AS sgp "
                  + "INNER JOIN gene_panel_to_gene_derived AS gpg ON sgp.gene_panel_id = gpg.gene_panel_id "
                  + "WHERE sgp.sample_unique_id IN (")
          .append(sampleCohortSubquery)
          .append(
              ") AND gpg.gene = :gd_hugoGeneSymbol AND sgp.alteration_type = 'MUTATION_EXTENDED') ");
    } else {
      List<String> hugoSymbols =
          genomicDataFilters.stream().map(GenomicDataFilter::hugoGeneSymbol).distinct().toList();
      params.put("gd_hugoSymbols", hugoSymbols);
      sql.append("AND hugo_gene_symbol IN (:gd_hugoSymbols)) ");
    }

    String sampleIdsSelect =
        includeSampleIds
            ? "arrayStringConcat(groupArray(DISTINCT sample_unique_id), ',') AS sampleIdsStr"
            : "'' AS sampleIdsStr";

    sql.append(
            "SELECT hugo_gene_symbol AS hugoGeneSymbol, 'mutations' AS profileType, "
                + "replace(mutation_type, '_', ' ') AS label, mutation_type AS value, "
                + "cast(COUNT(*) AS Int32) AS count, "
                + "cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS uniqueCount, ")
        .append(sampleIdsSelect)
        .append(" FROM mutated_samples GROUP BY hugo_gene_symbol, mutation_type");

    if (includeSampleIds) {
      sql.append(
          " UNION ALL SELECT :gd_hugoGeneSymbol AS hugoGeneSymbol, 'Not Mutated' AS profileType, "
              + "'Not Mutated' AS label, 'NOT_MUTATED' AS value, "
              + "cast(COUNT(*) AS Int32) AS count, "
              + "cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS uniqueCount, "
              + "arrayStringConcat(groupArray(DISTINCT sample_unique_id), ',') AS sampleIdsStr "
              + "FROM profiled_samples WHERE sample_unique_id NOT IN (SELECT sample_unique_id FROM mutated_samples) "
              + "UNION ALL SELECT :gd_hugoGeneSymbol AS hugoGeneSymbol, 'Not Profiled' AS profileType, "
              + "'Not Profiled' AS label, 'NOT_PROFILED' AS value, "
              + "cast(COUNT(*) AS Int32) AS count, "
              + "cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS uniqueCount, "
              + "arrayStringConcat(groupArray(DISTINCT sample_unique_id), ',') AS sampleIdsStr "
              + "FROM all_samples WHERE sample_unique_id NOT IN (SELECT sample_unique_id FROM profiled_samples)");
    }
    sql.append(" SETTINGS use_query_cache = 1");

    List<FlatGenomicCountRow> rows =
        jdbcClient.sql(sql.toString()).params(params).query(FLAT_MUTATION_TYPE_ROW_MAPPER).list();
    return groupRowsByGeneAndProfile(rows);
  }

  private static List<String> parseSampleIdsCsv(String csv) {
    if (csv == null || csv.isBlank()) {
      return List.of();
    }
    return Arrays.stream(csv.split(",")).filter(s -> !s.isEmpty()).toList();
  }

  private static List<GenomicDataCountItem> groupRowsByGeneAndProfile(
      List<FlatGenomicCountRow> rows) {
    if (rows.isEmpty()) {
      return List.of();
    }
    record ItemKey(String hugoGeneSymbol, String profileType) {}
    Map<ItemKey, List<GenomicDataCount>> grouped = new LinkedHashMap<>();
    for (FlatGenomicCountRow r : rows) {
      grouped
          .computeIfAbsent(new ItemKey(r.hugoGeneSymbol(), r.profileType()), k -> new ArrayList<>())
          .add(
              new GenomicDataCount(
                  r.value(), r.label(), r.count(), r.uniqueCount(), r.sampleIds()));
    }
    List<GenomicDataCountItem> result = new ArrayList<>(grouped.size());
    for (Map.Entry<ItemKey, List<GenomicDataCount>> entry : grouped.entrySet()) {
      result.add(
          new GenomicDataCountItem(
              entry.getKey().hugoGeneSymbol(),
              entry.getKey().profileType(),
              List.copyOf(entry.getValue())));
    }
    return List.copyOf(result);
  }
}
