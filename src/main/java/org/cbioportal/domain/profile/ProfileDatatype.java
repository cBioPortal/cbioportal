package org.cbioportal.domain.profile;

public enum ProfileDatatype {
  DISCRETE("DISCRETE"),
  CONTINUOUS("CONTINUOUS"),
  LOG2_VALUE("LOG2-VALUE"),
  Z_SCORE("Z-SCORE"),
  MAF("MAF"),
  SV("SV"),
  GISTIC("GISTIC"),
  LIMIT_VALUE("LIMIT-VALUE"),
  CATEGORICAL("CATEGORICAL");

  private final String dbValue;

  ProfileDatatype(String dbValue) {
    this.dbValue = dbValue;
  }

  public String dbValue() {
    return dbValue;
  }

  public static ProfileDatatype fromString(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (ProfileDatatype dt : values()) {
      if (dt.dbValue.equalsIgnoreCase(value) || dt.name().equalsIgnoreCase(value)) {
        return dt;
      }
    }
    return null;
  }
}
