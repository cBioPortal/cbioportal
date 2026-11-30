package org.cbioportal.domain.treatment;

public enum TemporalRelation {
  Pre,
  Post;

  public static TemporalRelation fromString(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (TemporalRelation rel : values()) {
      if (rel.name().equalsIgnoreCase(value)) {
        return rel;
      }
    }
    return null;
  }
}
