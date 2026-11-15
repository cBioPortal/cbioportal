package org.cbioportal.domain.assay;

import java.io.Serializable;
import java.util.Map;

public record GenericAssayMeta(
    String stableId,
    String entityType,
    Map<String, String> genericEntityMetaProperties)
    implements Serializable {

  public GenericAssayMeta(String stableId) {
    this(stableId, null, Map.of());
  }
}