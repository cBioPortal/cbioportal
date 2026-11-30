package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record DataFilter(List<DataFilterValue> values) implements Serializable {

  public boolean hasValues() {
    return values != null && !values.isEmpty();
  }
}
