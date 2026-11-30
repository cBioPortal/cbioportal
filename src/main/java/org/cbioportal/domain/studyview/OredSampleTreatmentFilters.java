package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record OredSampleTreatmentFilters(List<SampleTreatmentFilter> filters)
    implements Serializable {

  public boolean hasFilters() {
    return filters != null && !filters.isEmpty();
  }
}
