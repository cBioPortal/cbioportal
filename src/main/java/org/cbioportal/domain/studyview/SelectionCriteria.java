package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

/**
 * Immutable domain replacement for org.cbioportal.legacy.model.util.Select<T>.
 */
public record SelectionCriteria<T>(
    boolean hasAll,
    boolean inverse,
    List<T> values)
    implements Serializable {

  public static <T> SelectionCriteria<T> all() {
    return new SelectionCriteria<>(true, false, List.of());
  }

  public static <T> SelectionCriteria<T> none() {
    return new SelectionCriteria<>(false, false, List.of());
  }

  public static <T> SelectionCriteria<T> byValues(List<T> values) {
    return new SelectionCriteria<>(false, false, values == null ? List.of() : List.copyOf(values));
  }

  public static <T> SelectionCriteria<T> inverseOf(List<T> excludedValues) {
    return new SelectionCriteria<>(
        false, true, excludedValues == null ? List.of() : List.copyOf(excludedValues));
  }

  public boolean hasNone() {
    return !hasAll && !inverse && (values == null || values.isEmpty());
  }
}