package org.cbioportal.domain.cohort;

public enum SampleType {
  PRIMARY_SOLID_TUMOR("Primary Solid Tumor"),
  RECURRENT_SOLID_TUMOR("Recurrent Solid Tumor"),
  PRIMARY_BLOOD_TUMOR("Primary Blood Tumor"),
  RECURRENT_BLOOD_TUMOR("Recurrent Blood Tumor"),
  METASTATIC("Metastatic"),
  BLOOD_NORMAL("Blood Derived Normal"),
  SOLID_NORMAL("Solid Tissues Normal");

  private final String value;

  SampleType(String value) {
    this.value = value;
  }

  public String value() {
    return value;
  }

  public static SampleType fromString(String value) {
    if (value != null && !value.isBlank()) {
      for (SampleType sampleType : values()) {
        if (sampleType.value.equalsIgnoreCase(value)
            || sampleType.name().equalsIgnoreCase(value)) {
          return sampleType;
        }
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return value;
  }
}