package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalDataIdentifier(String studyId, String entityId) implements Serializable {

  public String toCompositeClickHouseKey() {
    return studyId + "_" + entityId;
  }
}
