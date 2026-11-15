package org.cbioportal.domain.clinical;

import java.io.Serializable;
import java.util.List;

public record ClinicalDataMultiStudyFilter(
    List<ClinicalDataIdentifier> identifiers,
    List<String> attributeIds)
    implements Serializable {

  public List<String> distinctStudyIds() {
    if (identifiers == null || identifiers.isEmpty()) {
      return List.of();
    }
    return identifiers.stream()
        .map(ClinicalDataIdentifier::studyId)
        .distinct()
        .toList();
  }

  public List<String> compositeUniqueIds() {
    if (identifiers == null || identifiers.isEmpty()) {
      return List.of();
    }
    return identifiers.stream()
        .map(ClinicalDataIdentifier::toCompositeClickHouseKey)
        .distinct()
        .toList();
  }
}