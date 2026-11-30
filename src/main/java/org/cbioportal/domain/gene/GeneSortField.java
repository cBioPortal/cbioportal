package org.cbioportal.domain.gene;

import java.util.Map;

public enum GeneSortField {
  ENTREZ_GENE_ID("entrezGeneId", "gene.entrez_gene_id"),
  HUGO_GENE_SYMBOL("hugoGeneSymbol", "gene.hugo_gene_symbol"),
  TYPE("type", "gene.type");

  private static final Map<String, GeneSortField> BY_API_NAME =
      Map.of(
          "entrezGeneId", ENTREZ_GENE_ID,
          "hugoGeneSymbol", HUGO_GENE_SYMBOL,
          "type", TYPE);

  private final String apiName;
  private final String sqlColumn;

  GeneSortField(String apiName, String sqlColumn) {
    this.apiName = apiName;
    this.sqlColumn = sqlColumn;
  }

  public static String resolveSqlColumnOrDefault(String sortBy) {
    if (sortBy == null || sortBy.isBlank()) {
      return HUGO_GENE_SYMBOL.sqlColumn;
    }
    GeneSortField matched = BY_API_NAME.get(sortBy);
    return matched != null ? matched.sqlColumn : HUGO_GENE_SYMBOL.sqlColumn;
  }
}
