package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GeneFilterQuery(
    String hugoGeneSymbol,
    Integer entrezGeneId,
    List<CnaAlterationType> alterations,
    boolean includeDriver,
    boolean includeVUS,
    boolean includeUnknownOncogenicity,
    SelectionCriteria<String> tiersSelect,
    boolean includeUnknownTier,
    boolean includeGermline,
    boolean includeSomatic,
    boolean includeUnknownStatus)
    implements Serializable {

  public static GeneFilterQuery simple(
      String hugoGeneSymbol, List<CnaAlterationType> alterations) {
    return new GeneFilterQuery(
        hugoGeneSymbol,
        null,
        alterations,
        true,
        true,
        true,
        SelectionCriteria.all(),
        true,
        true,
        true,
        true);
  }
}