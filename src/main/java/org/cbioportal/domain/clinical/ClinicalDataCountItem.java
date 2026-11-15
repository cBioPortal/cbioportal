package org.cbioportal.domain.clinical;

import java.io.Serializable;
import java.util.List;

public record ClinicalDataCountItem(
    String attributeId,
    List<ClinicalDataCount> counts)
    implements Serializable {

  public ClinicalDataCountItem withCounts(List<ClinicalDataCount> updatedCounts) {
    return new ClinicalDataCountItem(
        attributeId, updatedCounts == null ? List.of() : List.copyOf(updatedCounts));
  }
}