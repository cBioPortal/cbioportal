package org.cbioportal.domain.genomic.alteration.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.gene.GenePanelMapping;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;
import org.cbioportal.domain.genomic.alteration.EnrichmentType;
import org.cbioportal.domain.genomic.alteration.EntityToPanel;
import org.cbioportal.domain.genomic.alteration.MutSigResult;
import org.cbioportal.domain.genomic.alteration.util.AlterationFilterSqlBuilder;
import org.cbioportal.domain.genomic.cna.CopyNumberCountByGene;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.studyview.AlterationFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAlterationRepository implements AlterationRepository {

  private static final RowMapper<AlterationCountByGene> ALTERATION_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          AlterationCountByGene.raw(
              rs.getString(1), // 1: hugo_gene_symbol
              rs.getInt(2), // 2: entrez_gene_id
              rs.getInt(3), // 3: numberOfAlteredCases
              rs.getInt(4), // 4: numberOfAlteredCasesOnPanel
              rs.getInt(5) // 5: totalCount
              );

  private static final RowMapper<CopyNumberCountByGene> CNA_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          CopyNumberCountByGene.raw(
              rs.getString(1), // 1: hugo_gene_symbol
              rs.getInt(2), // 2: entrez_gene_id
              rs.getInt(3), // 3: cna_alteration
              rs.getString(4), // 4: cna_cytoband
              rs.getInt(5), // 5: numberOfAlteredCases
              rs.getInt(6), // 6: numberOfAlteredCasesOnPanel
              rs.getInt(7) // 7: totalCount
              );

  private static final RowMapper<EntityToPanel> ENTITY_TO_PANEL_ROW_MAPPER =
      (rs, rowNum) ->
          new EntityToPanel(
              rs.getString(1), // 1: entityUniqueId
              rs.getString(2), // 2: gene_panel_id
              rs.getString(3) // 3: genetic_profile_id
              );

  private static final RowMapper<GenePanelMapping> PANEL_TO_GENE_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanelMapping(
              rs.getString(1), // 1: gpgd.gene_panel_id
              rs.getInt(2), // 2: g.entrez_gene_id
              rs.getString(3) // 3: gpgd.gene (hugo_gene_symbol)
              );

  private static final RowMapper<MutSigResult> MUT_SIG_ROW_MAPPER =
      (rs, rowNum) ->
          new MutSigResult(
              rs.getInt(1), // 1: mut_sig.entrez_gene_id
              rs.getInt(2), // 2: mut_sig.cancer_study_id
              rs.getString(3), // 3: cancer_study.cancer_study_identifier
              rs.getString(4), // 4: gene.hugo_gene_symbol
              rs.getInt(5), // 5: mut_sig.rank
              rs.getInt(6), // 6: mut_sig.NumBasesCovered
              rs.getInt(7), // 7: mut_sig.NumMutations
              rs.getDouble(8), // 8: mut_sig.p_value
              rs.getDouble(9) // 9: mut_sig.q_value
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private final JdbcClient jdbcClient;

  public JdbcAlterationRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<AlterationCountByGene> getMutatedGenes(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    StringBuilder sql =
        new StringBuilder(
                """
                SELECT
                    hugo_gene_symbol,
                    entrez_gene_id,
                    cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS numberOfAlteredCases,
                    cast(COUNT(DISTINCT CASE WHEN off_panel = 0 THEN sample_unique_id END) AS Int32) AS numberOfAlteredCasesOnPanel,
                    cast(COUNT(*) AS Int32) AS totalCount
                FROM genomic_event_derived
                WHERE variant_type = 'mutation'
                  AND mutation_status != 'UNCALLED'
                  AND
                """)
            .append(sampleFilter);

    AlterationFilterSqlBuilder.appendMutationAlterationFilter(
        sql, params, studyViewFilterContext.alterationFilter(), "genomic_event_derived.");

    sql.append(
        " GROUP BY entrez_gene_id, hugo_gene_symbol "
            + "ORDER BY totalCount DESC, hugo_gene_symbol ASC "
            + "SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(ALTERATION_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<AlterationCountByGene> getStructuralVariantGenes(
      StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    StringBuilder sql =
        new StringBuilder(
                """
                SELECT
                    hugo_gene_symbol,
                    entrez_gene_id,
                    cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS numberOfAlteredCases,
                    cast(COUNT(DISTINCT CASE WHEN off_panel = 0 THEN sample_unique_id END) AS Int32) AS numberOfAlteredCasesOnPanel,
                    cast(COUNT(*) AS Int32) AS totalCount
                FROM genomic_event_derived
                WHERE variant_type = 'structural_variant'
                  AND
                """)
            .append(sampleFilter);

    AlterationFilterSqlBuilder.appendCustomAnnotationsFilter(
        sql, params, studyViewFilterContext.alterationFilter());
    AlterationFilterSqlBuilder.appendMutationStatusFilter(
        sql, studyViewFilterContext.alterationFilter(), "genomic_event_derived.");

    sql.append(
        " GROUP BY entrez_gene_id, hugo_gene_symbol "
            + "ORDER BY totalCount DESC, hugo_gene_symbol ASC "
            + "SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(ALTERATION_COUNT_ROW_MAPPER).list();
  }

  @Override
  public List<CopyNumberCountByGene> getCnaGenes(StudyViewFilterContext studyViewFilterContext) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    StringBuilder sql =
        new StringBuilder(
                """
                SELECT
                    hugo_gene_symbol,
                    entrez_gene_id,
                    toInt32OrZero(toString(cna_alteration)) AS alteration,
                    cna_cytoband,
                    cast(COUNT(DISTINCT sample_unique_id) AS Int32) AS numberOfAlteredCases,
                    cast(COUNT(DISTINCT CASE WHEN off_panel = 0 THEN sample_unique_id END) AS Int32) AS numberOfAlteredCasesOnPanel,
                    cast(COUNT(*) AS Int32) AS totalCount
                FROM genomic_event_derived
                WHERE variant_type = 'cna'
                  AND
                """)
            .append(sampleFilter);

    AlterationFilterSqlBuilder.appendCnaAlterationFilter(
        sql, params, studyViewFilterContext.alterationFilter(), "genomic_event_derived.");

    sql.append(
        " GROUP BY entrez_gene_id, hugo_gene_symbol, cna_alteration, cna_cytoband "
            + "ORDER BY totalCount DESC, hugo_gene_symbol ASC "
            + "SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(CNA_COUNT_ROW_MAPPER).list();
  }

  @Override
  public Map<String, Integer> getTotalProfiledCounts(
      StudyViewFilterContext studyViewFilterContext,
      String alterationType,
      List<MolecularProfile> molecularProfiles) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("alt_type", alterationType);
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "stgp.sample_unique_id", studyViewFilterContext, params);

    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                gptg.gene,
                cast(COUNT(*) AS Int32)
            FROM sample_to_gene_panel_derived AS stgp
            INNER JOIN gene_panel_to_gene_derived AS gptg
                ON stgp.gene_panel_id = gptg.gene_panel_id
            WHERE stgp.alteration_type = :alt_type
              AND stgp.gene_panel_id != 'WES'
            """);

    if (molecularProfiles != null && !molecularProfiles.isEmpty()) {
      List<String> profileIds =
          molecularProfiles.stream().map(MolecularProfile::molecularProfileId).toList();
      params.put("alt_profileIds", profileIds);
      sql.append(" AND stgp.genetic_profile_id IN (:alt_profileIds)");
    }

    sql.append(" AND ")
        .append(sampleFilter)
        .append(" GROUP BY gptg.gene SETTINGS use_query_cache = 1");

    Map<String, Integer> profiledByGene = new LinkedHashMap<>();
    jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(
            (rs, rowNum) -> {
              profiledByGene.put(rs.getString(1), rs.getInt(2)); // 1: gene, 2: count
              return null;
            })
        .list();
    return Map.copyOf(profiledByGene);
  }

  @Override
  public Map<String, Set<String>> getMatchingGenePanelIds(
      StudyViewFilterContext studyViewFilterContext, String alterationType) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("alt_type", alterationType);
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    String sql =
        "SELECT gene, gene_panel_id FROM gene_panel_to_gene_derived "
            + "WHERE gene_panel_id IN ("
            + "SELECT DISTINCT gene_panel_id FROM sample_to_gene_panel_derived "
            + "WHERE alteration_type = :alt_type AND "
            + sampleFilter
            + ") GROUP BY gene, gene_panel_id SETTINGS use_query_cache = 1";

    Map<String, Set<String>> panelsByGene = new LinkedHashMap<>();
    jdbcClient
        .sql(sql)
        .params(params)
        .query(
            (rs, rowNum) -> {
              panelsByGene
                  .computeIfAbsent(rs.getString(1), k -> new LinkedHashSet<>()) // 1: gene
                  .add(rs.getString(2)); // 2: gene_panel_id
              return null;
            })
        .list();
    return panelsByGene;
  }

  @Override
  public int getEntityProfileCountWithoutPanelData(
      StudyViewFilterContext studyViewFilterContext, String alterationType) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("alt_type", alterationType);
    String sampleFilter =
        StudyViewFilterSqlBuilder.applyUsingSampleId(
            "sample_unique_id", studyViewFilterContext, params);

    String sql =
        "SELECT cast(COUNT(DISTINCT sample_unique_id) AS Int32) "
            + "FROM sample_to_gene_panel_derived "
            + "WHERE alteration_type = :alt_type AND gene_panel_id = 'WES' AND "
            + sampleFilter
            + " SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  @Override
  public List<EntityToPanel> getEntityToGenePanels(
      List<String> entityUniqueIds,
      List<String> profileIds,
      EnrichmentType enrichmentType) {
    if (entityUniqueIds == null
        || entityUniqueIds.isEmpty()
        || profileIds == null
        || profileIds.isEmpty()) {
      return List.of();
    }
    String field = enrichmentType.clickHouseColumn();
    String sql =
        "SELECT DISTINCT sd."
            + field
            + ", sgpd.gene_panel_id, sgpd.genetic_profile_id "
            + "FROM sample_to_gene_panel_derived AS sgpd "
            + "INNER JOIN sample_derived AS sd ON sgpd.sample_unique_id = sd.sample_unique_id "
            + "WHERE sd."
            + field
            + " IN (:entityUniqueIds) "
            + "AND sgpd.genetic_profile_id IN (:profileIds) "
            + "SETTINGS use_query_cache = 1";

    return jdbcClient
        .sql(sql)
        .param("entityUniqueIds", entityUniqueIds)
        .param("profileIds", profileIds)
        .query(ENTITY_TO_PANEL_ROW_MAPPER)
        .list();
  }

  @Override
  public Map<String, List<GenePanelMapping>> getGenePanelsToGenes() {
    String sql =
        """
        SELECT
            gpgd.gene_panel_id,
            g.entrez_gene_id,
            gpgd.gene
        FROM gene_panel_to_gene_derived AS gpgd
        INNER JOIN gene AS g ON g.hugo_gene_symbol = gpgd.gene
        SETTINGS use_query_cache = 1
        """;
    List<GenePanelMapping> rows = jdbcClient.sql(sql).query(PANEL_TO_GENE_ROW_MAPPER).list();
    Map<String, List<GenePanelMapping>> byPanel = new LinkedHashMap<>();
    for (GenePanelMapping m : rows) {
      byPanel.computeIfAbsent(m.genePanelId(), k -> new ArrayList<>()).add(m);
    }
    return Map.copyOf(byPanel);
  }

  @Override
  public List<AlterationCountByGene> getAlterationCountByGeneGivenSamplesAndMolecularProfiles(
      Collection<String> samples,
      Collection<String> molecularProfiles,
      AlterationFilter alterationFilter) {
    return getAlterationCountByGeneGivenEntityIds(
        "sample_unique_id", samples, molecularProfiles, alterationFilter);
  }

  @Override
  public List<AlterationCountByGene> getAlterationCountByGeneGivenPatientsAndMolecularProfiles(
      Collection<String> patients,
      Collection<String> molecularProfiles,
      AlterationFilter alterationFilter) {
    return getAlterationCountByGeneGivenEntityIds(
        "patient_unique_id", patients, molecularProfiles, alterationFilter);
  }

  @Override
  public List<MutSigResult> getSignificantlyMutatedGenes(
      String studyId,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                mut_sig.entrez_gene_id,
                mut_sig.cancer_study_id,
                cancer_study.cancer_study_identifier,
                gene.hugo_gene_symbol,
                mut_sig.`rank`,
                mut_sig.NumBasesCovered,
                mut_sig.NumMutations,
                mut_sig.p_value,
                mut_sig.q_value
            FROM mut_sig
            INNER JOIN cancer_study ON mut_sig.cancer_study_id = cancer_study.cancer_study_id
            INNER JOIN gene ON mut_sig.entrez_gene_id = gene.entrez_gene_id
            WHERE cancer_study.cancer_study_identifier = :studyId
            ORDER BY mut_sig.entrez_gene_id ASC, mut_sig.cancer_study_id ASC
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(MUT_SIG_ROW_MAPPER).list();
  }

  @Override
  public CountMeta getMetaSignificantlyMutatedGenes(String studyId) {
    String sql =
        """
        SELECT COUNT(*)
        FROM mut_sig
        INNER JOIN cancer_study ON mut_sig.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(COUNT_META_ROW_MAPPER).single();
  }

  private List<AlterationCountByGene> getAlterationCountByGeneGivenEntityIds(
      String uniqueIdColumn,
      Collection<String> entityIds,
      Collection<String> molecularProfiles,
      AlterationFilter alterationFilter) {
    if (entityIds == null
        || entityIds.isEmpty()
        || molecularProfiles == null
        || molecularProfiles.isEmpty()) {
      return List.of();
    }
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("entityIds", entityIds);
    params.put("molecularProfiles", molecularProfiles);

    StringBuilder sql =
        new StringBuilder("SELECT ged.hugo_gene_symbol, ifNull(ged.entrez_gene_id, 0), ")
            .append("cast(COUNT(DISTINCT ")
            .append(uniqueIdColumn)
            .append(") AS Int32), ")
            .append("cast(COUNT(DISTINCT CASE WHEN off_panel = 0 THEN ")
            .append(uniqueIdColumn)
            .append(" END) AS Int32), ")
            .append("cast(COUNT(*) AS Int32) ")
            .append("FROM genomic_event_derived AS ged ")
            .append("WHERE ged.mutation_status != 'UNCALLED' ")
            .append("AND ged.genetic_profile_stable_id IN (:molecularProfiles) ")
            .append("AND ")
            .append(uniqueIdColumn)
            .append(" IN (:entityIds)");

    if (alterationFilter != null) {
      AlterationFilterSqlBuilder.appendMutationAlterationFilter(
          sql, params, alterationFilter, "ged.");
      AlterationFilterSqlBuilder.appendCnaAlterationFilter(sql, params, alterationFilter, "ged.");
      if (Boolean.FALSE.equals(alterationFilter.structuralVariants())) {
        sql.append(" AND ged.variant_type != 'structural_variant'");
      }
    }

    sql.append(" GROUP BY ged.entrez_gene_id, ged.hugo_gene_symbol");
    return jdbcClient.sql(sql.toString()).params(params).query(ALTERATION_COUNT_ROW_MAPPER).list();
  }
}