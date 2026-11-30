package org.cbioportal.domain.common.exception;

public final class SampleNotFoundException extends DomainNotFoundException {

  private final String studyId;
  private final String sampleId;

  public SampleNotFoundException(String studyId, String sampleId) {
    super("Sample not found: " + sampleId + " in study: " + studyId);
    this.studyId = studyId;
    this.sampleId = sampleId;
  }

  public String studyId() {
    return studyId;
  }

  public String sampleId() {
    return sampleId;
  }
}
