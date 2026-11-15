package org.cbioportal.domain.genomic.coexpression;

import java.io.Serializable;

public record CoExpression(
    String geneticEntityId,
    String geneticEntityType,
    Double spearmansCorrelation,
    Double pValue)
    implements Serializable {

  public static final String ENTITY_TYPE_GENE = "GENE";

  public static CoExpression forGene(
      int entrezGeneId, Double spearmansCorrelation, Double pValue) {
    return new CoExpression(
        String.valueOf(entrezGeneId), ENTITY_TYPE_GENE, spearmansCorrelation, pValue);
  }
}