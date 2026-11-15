package org.cbioportal.domain.gene.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.GeneAlias;
import org.cbioportal.domain.gene.GeneSortField;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcGeneRepository implements GeneRepository {

  private static final RowMapper<Gene> GENE_SUMMARY_ROW_MAPPER =
      (rs, rowNum) ->
          new Gene(
              rs.getInt(1), // 1: entrez_gene_id
              rs.getString(2), // 2: hugo_gene_symbol
              rs.getString(3) // 3: type
              );

  private static final RowMapper<Gene> GENE_ID_ROW_MAPPER =
      (rs, rowNum) ->
          Gene.idOnly(
              rs.getInt(1), // 1: entrez_gene_id
              rs.getString(2) // 2: hugo_gene_symbol
              );

  private static final RowMapper<GeneAlias> GENE_ALIAS_ROW_MAPPER =
      (rs, rowNum) ->
          new GeneAlias(
              rs.getInt(1), // 1: entrez_gene_id
              rs.getString(2) // 2: lower_gene_alias
              );

  private static final RowMapper<String> STRING_ROW_MAPPER = (rs, rowNum) -> rs.getString(1);

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1)); // 1: totalCount

  private final JdbcClient jdbcClient;

  public JdbcGeneRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<Gene> getGenes(
      String keyword,
      String alias,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    boolean idOnly = projection == ProjectionType.ID;
    StringBuilder sql =
        new StringBuilder(
            idOnly
                ? "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol FROM gene"
                : "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol, gene.type FROM gene");
    Map<String, Object> params = new LinkedHashMap<>();

    appendJoinAndWhere(sql, params, keyword, alias);

    if (keyword != null && !keyword.isBlank()) {
      params.put("keywordPrefix", keyword.trim() + "%");
      sql.append(
          " ORDER BY CASE WHEN gene.hugo_gene_symbol ILIKE :keywordPrefix THEN 0 ELSE 1 END, "
              + "gene.hugo_gene_symbol ASC");
    } else if (idOnly) {
      sql.append(" ORDER BY gene.entrez_gene_id ASC");
    } else if (sortBy != null && !sortBy.isBlank()) {
      String safeColumn = GeneSortField.resolveSqlColumnOrDefault(sortBy);
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeColumn).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY gene.hugo_gene_symbol ASC");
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
        .query(idOnly ? GENE_ID_ROW_MAPPER : GENE_SUMMARY_ROW_MAPPER)
        .list();
  }

  @Override
  public CountMeta getMetaGenes(String keyword, String alias) {
    StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM gene");
    Map<String, Object> params = new LinkedHashMap<>();
    appendJoinAndWhere(sql, params, keyword, alias);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public Optional<Gene> getGeneByEntrezGeneId(int entrezGeneId) {
    String sql =
        """
        SELECT
            gene.entrez_gene_id,
            gene.hugo_gene_symbol,
            gene.type
        FROM gene
        WHERE gene.entrez_gene_id = :entrezGeneId
        LIMIT 1
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("entrezGeneId", entrezGeneId)
        .query(GENE_SUMMARY_ROW_MAPPER)
        .optional();
  }

  @Override
  public List<Gene> getGenesByHugoGeneSymbol(String hugoGeneSymbol) {
    String sql =
        """
        SELECT
            gene.entrez_gene_id,
            gene.hugo_gene_symbol,
            gene.type
        FROM gene
        WHERE upper(gene.hugo_gene_symbol) = upper(:hugoGeneSymbol)
        ORDER BY gene.entrez_gene_id ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("hugoGeneSymbol", hugoGeneSymbol)
        .query(GENE_SUMMARY_ROW_MAPPER)
        .list();
  }

  @Override
  public List<Gene> getGenesByEntrezGeneIds(
      Collection<Integer> entrezGeneIds, ProjectionType projection) {
    if (entrezGeneIds == null || entrezGeneIds.isEmpty()) {
      return List.of();
    }
    boolean idOnly = projection == ProjectionType.ID;
    String sql =
        (idOnly
                ? "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol "
                : "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol, gene.type ")
            + "FROM gene WHERE gene.entrez_gene_id IN (:entrezGeneIds) SETTINGS use_query_cache = 1";
    return jdbcClient
        .sql(sql)
        .param("entrezGeneIds", entrezGeneIds)
        .query(idOnly ? GENE_ID_ROW_MAPPER : GENE_SUMMARY_ROW_MAPPER)
        .list();
  }

  @Override
  public CountMeta getMetaGenesByEntrezGeneIds(Collection<Integer> entrezGeneIds) {
    if (entrezGeneIds == null || entrezGeneIds.isEmpty()) {
      return new CountMeta(0L);
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM gene
        WHERE gene.entrez_gene_id IN (:entrezGeneIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("entrezGeneIds", entrezGeneIds)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<Gene> getGenesByHugoGeneSymbols(
      Collection<String> hugoGeneSymbols, ProjectionType projection) {
    if (hugoGeneSymbols == null || hugoGeneSymbols.isEmpty()) {
      return List.of();
    }
    boolean idOnly = projection == ProjectionType.ID;
    String sql =
        (idOnly
                ? "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol "
                : "SELECT gene.entrez_gene_id, gene.hugo_gene_symbol, gene.type ")
            + "FROM gene WHERE gene.hugo_gene_symbol IN (:hugoGeneSymbols) SETTINGS use_query_cache = 1";
    return jdbcClient
        .sql(sql)
        .param("hugoGeneSymbols", hugoGeneSymbols)
        .query(idOnly ? GENE_ID_ROW_MAPPER : GENE_SUMMARY_ROW_MAPPER)
        .list();
  }

  @Override
  public CountMeta getMetaGenesByHugoGeneSymbols(Collection<String> hugoGeneSymbols) {
    if (hugoGeneSymbols == null || hugoGeneSymbols.isEmpty()) {
      return new CountMeta(0L);
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM gene
        WHERE gene.hugo_gene_symbol IN (:hugoGeneSymbols)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("hugoGeneSymbols", hugoGeneSymbols)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<String> getAliasesOfGeneByEntrezGeneId(int entrezGeneId) {
    String sql =
        """
        SELECT gene_alias.gene_alias
        FROM gene_alias
        WHERE gene_alias.entrez_gene_id = :entrezGeneId
        ORDER BY gene_alias.gene_alias ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("entrezGeneId", entrezGeneId)
        .query(STRING_ROW_MAPPER)
        .list();
  }

  @Override
  public List<String> getAliasesOfGeneByHugoGeneSymbol(String hugoGeneSymbol) {
    String sql =
        """
        SELECT gene_alias.gene_alias
        FROM gene_alias
        INNER JOIN gene ON gene_alias.entrez_gene_id = gene.entrez_gene_id
        WHERE gene.hugo_gene_symbol = :hugoGeneSymbol
        ORDER BY gene_alias.gene_alias ASC
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("hugoGeneSymbol", hugoGeneSymbol)
        .query(STRING_ROW_MAPPER)
        .list();
  }

  @Override
  public List<GeneAlias> getAllAliases() {
    String sql =
        """
        SELECT
            gene_alias.entrez_gene_id,
            lower(gene_alias.gene_alias)
        FROM gene_alias
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).query(GENE_ALIAS_ROW_MAPPER).list();
  }

  private static void appendJoinAndWhere(
      StringBuilder sql, Map<String, Object> params, String keyword, String alias) {
    if (alias != null && !alias.isBlank()) {
      sql.append(" INNER JOIN gene_alias ON gene.entrez_gene_id = gene_alias.entrez_gene_id");
    }
    List<String> predicates = new ArrayList<>();
    if (alias != null && !alias.isBlank()) {
      params.put("alias", alias);
      predicates.add("gene_alias.gene_alias = :alias");
    }
    if (keyword != null && !keyword.isBlank()) {
      String[] tokens = keyword.trim().split("\\s+");
      for (int i = 0; i < tokens.length; i++) {
        String key = "kw" + i;
        params.put(key, tokens[i] + "%");
        predicates.add("gene.hugo_gene_symbol ILIKE :" + key);
      }
    }
    if (!predicates.isEmpty()) {
      sql.append(" WHERE ").append(String.join(" AND ", predicates));
    }
  }
}