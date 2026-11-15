package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenomicDataFilter(
    String hugoGeneSymbol,
    String profileType,
    List<DataFilterValue> values)
    implements Serializable {

  public boolean hasValues() {
    return values != null && !values.isEmpty();
  }

  public boolean isCategoricalCnaOrGistic() {
    return "cna".equalsIgnoreCase(profileType) || "gistic".equalsIgnoreCase(profileType);
  }
}