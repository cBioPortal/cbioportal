package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.math.BigDecimal;

public record DataFilterValue(BigDecimal start, BigDecimal end, String value)
    implements Serializable {

  public static DataFilterValue ofValue(String value) {
    return new DataFilterValue(null, null, value);
  }

  public static DataFilterValue ofRange(BigDecimal start, BigDecimal end) {
    return new DataFilterValue(start, end, null);
  }

  public boolean isNA() {
    return "NA".equals(value);
  }

  public boolean isCategoricalValue() {
    return value != null && start == null && end == null;
  }

  public boolean isNumericalRange() {
    return start != null || end != null;
  }
}
