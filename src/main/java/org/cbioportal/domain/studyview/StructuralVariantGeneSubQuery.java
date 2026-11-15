package org.cbioportal.domain.studyview;

import java.io.Serializable;

public record StructuralVariantGeneSubQuery(
    String hugoSymbol,
    Integer entrezGeneId,
    SpecialGeneValue specialValue)
    implements Serializable {

  public enum SpecialGeneValue {
    ANY_GENE,
    NO_GENE
  }
}