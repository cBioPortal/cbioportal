package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record AndedSampleTreatmentFilters(List<OredSampleTreatmentFilters> filters)
    implements Serializable {

  public boolean hasFilters() {
    return filters != null && !filters.isEmpty();
  }
}
