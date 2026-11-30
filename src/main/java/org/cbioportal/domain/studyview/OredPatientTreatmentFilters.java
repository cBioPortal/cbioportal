package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record OredPatientTreatmentFilters(List<PatientTreatmentFilter> filters)
    implements Serializable {

  public boolean hasFilters() {
    return filters != null && !filters.isEmpty();
  }
}
