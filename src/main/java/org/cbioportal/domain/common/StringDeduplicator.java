package org.cbioportal.domain.common;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Lightweight per-query string interner for low-cardinality columns (studyId, clinicalAttributeId,
 * molecularProfileId, hugoSymbol). Avoids global String.intern() lock contention while eliminating
 * duplicate heap allocations.
 */
public final class StringDeduplicator {

  private final Map<String, String> pool;

  public StringDeduplicator() {
    this(256);
  }

  public StringDeduplicator(int initialCapacity) {
    this.pool = new HashMap<>(initialCapacity);
  }

  public String intern(String value) {
    if (value == null) {
      return null;
    }
    return pool.computeIfAbsent(value, Function.identity());
  }

  public int size() {
    return pool.size();
  }
}
