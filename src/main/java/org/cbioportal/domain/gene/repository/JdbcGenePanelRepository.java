package org.cbioportal.domain.gene.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.GenePanel;
import org.cbioportal.domain.gene.GenePanelData;
import org.cbioportal.domain.gene.GenePanelMapping;
import org.cbioportal.domain.gene.GenePanelMatrixItem;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcGenePanelRepository implements GenePanelRepository {

  private static final RowMapper<GenePanel> ID_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanel(
              rs.getInt(1), // 1: gene_panel.internal_id
              rs.getString(2), // 2: gene_panel.stable_id
              null,
              List.of());

  private static final RowMapper<GenePanel> SUMMARY_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanel(
              rs.getInt(1), // 1: gene_panel.internal_id
              rs.getString(2), // 2: gene_panel.stable_id
              rs.getString(3), // 3: gene_panel.description
              List.of());

  private static final RowMapper<GenePanelMapping> PANEL_MAPPING_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanelMapping(
              rs.getString(1), // 1: gene_panel.stable_id
              rs.getInt(2), // 2: gene_panel_list.gene_id
              rs.getString(3) // 3: gene.hugo_gene_symbol
              );

  private static final RowMapper<GenePanelData> GENE_PANEL_DATA_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanelData(
              rs.getString(1), // 1: genePanelId
              rs.getString(2), // 2: sampleId
              rs.getString(3), // 3: patientId
              rs.getString(4), // 4: studyId
              rs.getString(5), // 5: molecularProfileId
              rs.getBoolean(6) // 6: profiled
              );

  private static final RowMapper<GenePanelMatrixItem> MATRIX_ITEM_ROW_MAPPER =
      (rs, rowNum) ->
          new GenePanelMatrixItem(
              rs.getInt(1), // 1: sp.sample_id
              rs.getString(2), // 2: s.stable_id
              rs.getString(3), // 3: gp.stable_id
              rs.getString(4) // 4: gpan.stable_id
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private static final String SELECT_GENE_PANEL_DATA_SQL =
      """
      SELECT
          nullIf(gene_panel.stable_id, ''),
          sample.stable_id,
          patient.stable_id,
          cancer_study.cancer_study_identifier,
          genetic_profile.stable_id,
          COALESCE(sample_profile.genetic_profile_id, 0) != 0
      FROM sample
      INNER JOIN patient ON sample.patient_id = patient.internal_id
      INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
      LEFT JOIN genetic_profile ON cancer_study.cancer_study_id = genetic_profile.cancer_study_id
      LEFT JOIN sample_profile
          ON sample_profile.genetic_profile_id = genetic_profile.genetic_profile_id
         AND sample.internal_id = sample_profile.sample_id
      LEFT JOIN gene_panel ON sample_profile.panel_id = gene_panel.internal_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcGenePanelRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<GenePanel> getAllGenePanels(
      ProjectionType projection, int pageSize, int pageNumber, String sortBy, String direction) {
    boolean idOnly = projection == ProjectionType.ID;
    StringBuilder sql =
        new StringBuilder(
            idOnly
                ? "SELECT gene_panel.internal_id, gene_panel.stable_id FROM gene_panel"
                : "SELECT gene_panel.internal_id, gene_panel.stable_id, gene_panel.description FROM gene_panel");
    Map<String, Object> params = new LinkedHashMap<>();

    String safeCol =
        "description".equalsIgnoreCase(sortBy) && !idOnly
            ? "gene_panel.description"
            : "gene_panel.stable_id";
    String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
    sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    List<GenePanel> panels =
        jdbcClient
            .sql(sql.toString())
            .params(params)
            .query(idOnly ? ID_ROW_MAPPER : SUMMARY_ROW_MAPPER)
            .list();
    return attachGenesIfDetailed(panels, projection);
  }

  @Override
  public CountMeta getMetaGenePanels() {
    String sql = "SELECT COUNT(*) FROM gene_panel SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public Optional<GenePanel> getGenePanel(String genePanelId, ProjectionType projection) {
    boolean idOnly = projection == ProjectionType.ID;
    String sql =
        (idOnly
                ? "SELECT gene_panel.internal_id, gene_panel.stable_id "
                : "SELECT gene_panel.internal_id, gene_panel.stable_id, gene_panel.description ")
            + "FROM gene_panel WHERE gene_panel.stable_id = :genePanelId LIMIT 1 SETTINGS use_query_cache = 1";
    Optional<GenePanel> panelOpt =
        jdbcClient
            .sql(sql)
            .param("genePanelId", genePanelId)
            .query(idOnly ? ID_ROW_MAPPER : SUMMARY_ROW_MAPPER)
            .optional();
    if (panelOpt.isPresent() && projection == ProjectionType.DETAILED) {
      return Optional.of(attachGenesIfDetailed(List.of(panelOpt.get()), projection).getFirst());
    }
    return panelOpt;
  }

  @Override
  public List<GenePanel> fetchGenePanels(
      Collection<String> genePanelIds, ProjectionType projection) {
    if (genePanelIds == null || genePanelIds.isEmpty()) {
      return List.of();
    }
    boolean idOnly = projection == ProjectionType.ID;
    String sql =
        (idOnly
                ? "SELECT gene_panel.internal_id, gene_panel.stable_id "
                : "SELECT gene_panel.internal_id, gene_panel.stable_id, gene_panel.description ")
            + "FROM gene_panel WHERE gene_panel.stable_id IN (:genePanelIds) "
            + "ORDER BY gene_panel.stable_id ASC SETTINGS use_query_cache = 1";
    List<GenePanel> panels =
        jdbcClient
            .sql(sql)
            .param("genePanelIds", genePanelIds)
            .query(idOnly ? ID_ROW_MAPPER : SUMMARY_ROW_MAPPER)
            .list();
    return attachGenesIfDetailed(panels, projection);
  }

  @Override
  public List<GenePanelData> getGenePanelDataBySampleListId(
      String molecularProfileId, String sampleListId) {
    String sql =
        SELECT_GENE_PANEL_DATA_SQL
            + """
             INNER JOIN sample_list_list AS sll ON sll.sample_id = sample.internal_id
             INNER JOIN sample_list AS sl ON sll.list_id = sl.list_id
             WHERE genetic_profile.stable_id = :molecularProfileId
               AND sl.stable_id = :sampleListId
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("molecularProfileId", molecularProfileId)
        .param("sampleListId", sampleListId)
        .query(GENE_PANEL_DATA_ROW_MAPPER)
        .list();
  }

  @Override
  public List<GenePanelData> getGenePanelDataBySampleIds(
      String molecularProfileId, Collection<String> sampleIds) {
    if (sampleIds != null && sampleIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql =
        new StringBuilder(SELECT_GENE_PANEL_DATA_SQL)
            .append(" WHERE genetic_profile.stable_id = :molecularProfileId");
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("molecularProfileId", molecularProfileId);
    if (sampleIds != null) {
      sql.append(" AND sample.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(GENE_PANEL_DATA_ROW_MAPPER).list();
  }

  @Override
  public Stream<GenePanelData> streamGenePanelDataByMolecularProfileIds(
      Collection<String> molecularProfileIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return Stream.empty();
    }
    String sql =
        SELECT_GENE_PANEL_DATA_SQL + " WHERE genetic_profile.stable_id IN (:molecularProfileIds)";
    return jdbcClient
        .sql(sql)
        .param("molecularProfileIds", molecularProfileIds)
        .query(GENE_PANEL_DATA_ROW_MAPPER)
        .stream();
  }

  @Override
  public boolean hasGenePanelMatrix(String studyId, Collection<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count() > 0
            FROM sample_profile AS sp
            INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = sp.genetic_profile_id
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = gp.cancer_study_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.internal_id = sp.sample_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        " WHERE cs.cancer_study_identifier = :studyId AND sp.panel_id IS NOT NULL SETTINGS use_query_cache = 1");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  @Override
  public Stream<GenePanelMatrixItem> streamGenePanelMatrix(
      String studyId, Collection<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                sp.sample_id,
                s.stable_id,
                gp.stable_id,
                gpan.stable_id
            FROM sample_profile AS sp
            INNER JOIN sample AS s ON s.internal_id = sp.sample_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        """
         INNER JOIN gene_panel AS gpan ON gpan.internal_id = sp.panel_id
         INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = sp.genetic_profile_id
         INNER JOIN cancer_study AS cs ON cs.cancer_study_id = gp.cancer_study_id
         WHERE cs.cancer_study_identifier = :studyId
         ORDER BY sp.sample_id ASC
         """);

    return jdbcClient.sql(sql.toString()).params(params).query(MATRIX_ITEM_ROW_MAPPER).stream();
  }

  @Override
  public List<String> getDistinctGeneProfileIdsWithGenePanelMatrix(
      String studyId, Collection<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT DISTINCT gp.stable_id
            FROM sample_profile AS sp
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.internal_id = sp.sample_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(
        """
         INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = sp.genetic_profile_id
         INNER JOIN cancer_study AS cs ON cs.cancer_study_id = gp.cancer_study_id
         WHERE cs.cancer_study_identifier = :studyId
           AND sp.panel_id IS NOT NULL
         ORDER BY gp.stable_id ASC
         SETTINGS use_query_cache = 1
         """);

    return jdbcClient.sql(sql.toString()).params(params).query(STRING_ROW_MAPPER).list();
  }

  private List<GenePanel> attachGenesIfDetailed(List<GenePanel> panels, ProjectionType projection) {
    if (projection != ProjectionType.DETAILED || panels.isEmpty()) {
      return panels;
    }
    List<String> panelIds = panels.stream().map(GenePanel::genePanelId).toList();
    String sql =
        """
        SELECT
            gene_panel.stable_id,
            gene_panel_list.gene_id,
            gene.hugo_gene_symbol
        FROM gene_panel_list
        INNER JOIN gene_panel ON gene_panel_list.internal_id = gene_panel.internal_id
        INNER JOIN gene ON gene_panel_list.gene_id = gene.entrez_gene_id
        WHERE gene_panel.stable_id IN (:panelIds)
        ORDER BY gene.hugo_gene_symbol ASC
        SETTINGS use_query_cache = 1
        """;
    List<GenePanelMapping> mappings =
        jdbcClient.sql(sql).param("panelIds", panelIds).query(PANEL_MAPPING_ROW_MAPPER).list();

    Map<String, List<GenePanelMapping>> byPanelId = new LinkedHashMap<>();
    for (GenePanelMapping m : mappings) {
      byPanelId.computeIfAbsent(m.genePanelId(), k -> new ArrayList<>()).add(m);
    }

    return panels.stream()
        .map(
            p ->
                new GenePanel(
                    p.internalId(),
                    p.genePanelId(),
                    p.description(),
                    List.copyOf(byPanelId.getOrDefault(p.genePanelId(), List.of()))))
        .toList();
  }
}
