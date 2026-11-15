package org.cbioportal.domain.gene;

import java.io.Serializable;

public record Gene(
    int entrezGeneId,
    String hugoGeneSymbol,
    String type)
    implements Serializable {

  public static Gene idOnly(int entrezGeneId, String hugoGeneSymbol) {
    return new Gene(entrezGeneId, hugoGeneSymbol, null);
  }
}