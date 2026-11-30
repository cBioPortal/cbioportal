package org.cbioportal.application.file.export.repositories;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.GenePanelMatrixItem;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcGenePanelMatrixExportRepository implements GenePanelMatrixRepository {

  private static final RowMapper<GenePanelMatrixItem> MATRIX_ITEM_ROW_MAPPER =
      (rs, rowNum) -> {
        GenePanelMatrixItem item = new GenePanelMatrixItem();
        item.setRowKey(rs.getInt(1)); // 1: sp.sample_id
        item.setSampleStableId(rs.getString(2)); // 2: s.stable_id
        item.setGeneticProfileStableId(rs.getString(3)); // 3: gp.stable_id
        item.setGenePanelStableId(rs.getString(4)); // 4: gpan.stable_id
        return item;
      };

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private final JdbcClient jdbcClient;

  public JdbcGenePanelMatrixExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public boolean hasGenePanelMatrix(String studyId, Set<String> sampleIds) {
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
    sql.append(" WHERE cs.cancer_study_identifier = :studyId AND sp.panel_id IS NOT NULL");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  @Override
  public CloseableIterator<GenePanelMatrixItem> getGenePanelMatrix(
      String studyId, Set<String> sampleIds) {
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

    Stream<GenePanelMatrixItem> stream =
        jdbcClient.sql(sql.toString()).params(params).query(MATRIX_ITEM_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public List<String> getDistinctGeneProfileIdsWithGenePanelMatrix(
      String studyId, Set<String> sampleIds) {
    StringBuilder sql = new StringBuilder("SELECT DISTINCT gp.stable_id FROM sample_profile AS sp");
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
        """);

    return jdbcClient.sql(sql.toString()).params(params).query(STRING_ROW_MAPPER).list();
  }
}
