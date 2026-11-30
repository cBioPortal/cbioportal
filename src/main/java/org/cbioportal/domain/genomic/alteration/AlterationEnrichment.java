package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;
import java.util.List;

public record AlterationEnrichment(
    int entrezGeneId,
    String hugoGeneSymbol,
    double pValue,
    Double qValue,
    List<CountSummary> counts)
    implements Serializable {

  public AlterationEnrichment withCountsAndPValue(
      List<CountSummary> updatedCounts, double updatedPValue) {
    return new AlterationEnrichment(
        entrezGeneId,
        hugoGeneSymbol,
        updatedPValue,
        qValue,
        updatedCounts == null ? List.of() : List.copyOf(updatedCounts));
  }
}
