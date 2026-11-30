package org.cbioportal.domain.genomic.alteration;

public enum EnrichmentType {
  SAMPLE("sample_unique_id"),
  PATIENT("patient_unique_id");

  private final String clickHouseColumn;

  EnrichmentType(String clickHouseColumn) {
    this.clickHouseColumn = clickHouseColumn;
  }

  public String clickHouseColumn() {
    return clickHouseColumn;
  }
}
