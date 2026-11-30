package org.cbioportal.domain.clinical;

public enum ClinicalDataType {
  SAMPLE("sample"),
  PATIENT("patient");

  private final String dbValue;

  ClinicalDataType(String dbValue) {
    this.dbValue = dbValue;
  }

  public String dbValue() {
    return dbValue;
  }

  public static ClinicalDataType fromBooleanPatientLevel(boolean patientAttribute) {
    return patientAttribute ? PATIENT : SAMPLE;
  }

  @Override
  public String toString() {
    return dbValue;
  }
}
