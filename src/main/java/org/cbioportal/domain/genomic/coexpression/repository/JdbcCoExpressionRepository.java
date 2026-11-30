package org.cbioportal.domain.genomic.coexpression.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.coexpression.CoExpressionResult;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCoExpressionRepository implements CoExpressionRepository {

  private static final RowMapper<CoExpressionResult> COEXPRESSION_ROW_MAPPER =
      (rs, rowNum) -> {
        int entrezGeneId = rs.getInt(1); // 1: entrezGeneId
        double rawCorr = rs.getDouble(2); // 2: spearmansCorrelation
        Double corr = rs.wasNull() || !Double.isFinite(rawCorr) ? null : rawCorr;
        int numSamples = rs.getInt(3); // 3: numSamples
        return new CoExpressionResult(entrezGeneId, corr, numSamples);
      };

  private final JdbcClient jdbcClient;

  public JdbcCoExpressionRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<CoExpressionResult> getCoExpressions(
      String cancerStudyIdentifierA,
      String profileTypeA,
      String cancerStudyIdentifierB,
      String profileTypeB,
      String hugoGeneSymbol,
      List<String> sampleUniqueIds,
      double threshold) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildCoExpressionSql(
            cancerStudyIdentifierA,
            profileTypeA,
            cancerStudyIdentifierB,
            profileTypeB,
            hugoGeneSymbol,
            sampleUniqueIds,
            threshold,
            params);
    return jdbcClient.sql(sql).params(params).query(COEXPRESSION_ROW_MAPPER).list();
  }

  @Override
  public Stream<CoExpressionResult> streamCoExpressions(
      String cancerStudyIdentifierA,
      String profileTypeA,
      String cancerStudyIdentifierB,
      String profileTypeB,
      String hugoGeneSymbol,
      List<String> sampleUniqueIds,
      double threshold) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildCoExpressionSql(
            cancerStudyIdentifierA,
            profileTypeA,
            cancerStudyIdentifierB,
            profileTypeB,
            hugoGeneSymbol,
            sampleUniqueIds,
            threshold,
            params);
    return jdbcClient.sql(sql).params(params).query(COEXPRESSION_ROW_MAPPER).stream();
  }

  private static String buildCoExpressionSql(
      String cancerStudyIdentifierA,
      String profileTypeA,
      String cancerStudyIdentifierB,
      String profileTypeB,
      String hugoGeneSymbol,
      List<String> sampleUniqueIds,
      double threshold,
      Map<String, Object> params) {
    params.put("studyA", cancerStudyIdentifierA);
    params.put("profileTypeA", profileTypeA);
    params.put("studyB", cancerStudyIdentifierB);
    params.put("profileTypeB", profileTypeB);
    params.put("hugoGeneSymbol", hugoGeneSymbol);
    params.put("threshold", threshold);

    String sampleFilter = "";
    if (sampleUniqueIds != null && !sampleUniqueIds.isEmpty()) {
      params.put("sampleUniqueIds", sampleUniqueIds);
      sampleFilter = " AND sample_unique_id IN (:sampleUniqueIds)";
    }

    return "WITH ref_values AS ("
        + "SELECT sample_unique_id, toFloat64OrNull(alteration_value) AS ref_val "
        + "FROM genetic_alteration_derived "
        + "WHERE cancer_study_identifier = :studyA "
        + "AND profile_type = :profileTypeA "
        + "AND hugo_gene_symbol = :hugoGeneSymbol "
        + "AND alteration_value != '' AND alteration_value != 'NA' "
        + "AND toFloat64OrNull(alteration_value) IS NOT NULL"
        + sampleFilter
        + "), per_gene AS ("
        + "SELECT g.entrez_gene_id AS entrezGeneId, "
        + "cast(count(*) AS Int32) AS numSamples, "
        + "uniqExact(toFloat64OrNull(d.alteration_value)) AS exactDistinct, "
        + "uniq(toFloat64OrNull(d.alteration_value)) AS approxDistinct, "
        + "groupArray(r.ref_val) AS refValues, "
        + "groupArray(toFloat64OrNull(d.alteration_value)) AS geneValues "
        + "FROM genetic_alteration_derived AS d "
        + "INNER JOIN ref_values AS r ON d.sample_unique_id = r.sample_unique_id "
        + "INNER JOIN gene AS g ON d.hugo_gene_symbol = g.hugo_gene_symbol "
        + "WHERE d.cancer_study_identifier = :studyB "
        + "AND d.profile_type = :profileTypeB "
        + "AND d.hugo_gene_symbol != :hugoGeneSymbol "
        + "AND d.alteration_value != '' AND d.alteration_value != 'NA' "
        + "AND toFloat64OrNull(d.alteration_value) IS NOT NULL "
        + "GROUP BY g.entrez_gene_id"
        + "), scored AS ("
        + "SELECT entrezGeneId, numSamples, "
        + "(numSamples >= 3 AND exactDistinct > 1 AND approxDistinct > numSamples / 2) AS validNumeric, "
        + "arrayReduce('rankCorr', if(exactDistinct > 1, refValues, [0., 1.]), if(exactDistinct > 1, geneValues, [0., 1.])) AS corr "
        + "FROM per_gene"
        + ") SELECT entrezGeneId, if(validNumeric AND isFinite(corr), corr, NULL) AS spearmansCorrelation, numSamples "
        + "FROM scored "
        + "WHERE (validNumeric AND isFinite(corr) AND abs(corr) >= :threshold) OR (NOT validNumeric) "
        + "SETTINGS max_bytes_before_external_group_by = 2000000000";
  }
}
