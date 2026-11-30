package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record ClinicalDataFilter(
    String attributeId,
    List<DataFilterValue> values,
    List<CustomSampleIdentifier> samples,
    String datatype,
    String displayName)
    implements Serializable {

  public ClinicalDataFilter(String attributeId, List<DataFilterValue> values) {
    this(attributeId, values, null, null, null);
  }

  public boolean hasValues() {
    return values != null && !values.isEmpty();
  }
}
