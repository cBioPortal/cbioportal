package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenericAssaySelectionFilter(
    String profileType, boolean patientLevel, List<List<GenericAssaySelectionValue>> values)
    implements Serializable {

  public boolean hasValues() {
    return values != null && !values.isEmpty();
  }
}
