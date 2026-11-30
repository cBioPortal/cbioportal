package org.cbioportal.domain.common.exception;

public final class SampleListNotFoundException extends DomainNotFoundException {

  private final String sampleListId;

  public SampleListNotFoundException(String sampleListId) {
    super("Sample list not found: " + sampleListId);
    this.sampleListId = sampleListId;
  }

  public String sampleListId() {
    return sampleListId;
  }
}
