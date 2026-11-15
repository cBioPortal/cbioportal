package org.cbioportal.domain.studyview;

/**
 * Pure domain replacement for org.cbioportal.legacy.model.CNA.
 */
public enum CnaAlterationType {
  HOMDEL("-2"),
  HETLOSS("-1"),
  DIPLOID("0"),
  GAIN("1"),
  AMP("2");

  private final String code;

  CnaAlterationType(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static CnaAlterationType fromCodeOrName(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (CnaAlterationType type : values()) {
      if (type.code.equals(value) || type.name().equalsIgnoreCase(value)) {
        return type;
      }
    }
    return null;
  }
}