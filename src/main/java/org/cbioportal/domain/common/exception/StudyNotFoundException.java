package org.cbioportal.domain.common.exception;

public final class StudyNotFoundException extends DomainNotFoundException {

  private final String studyId;

  public StudyNotFoundException(String studyId) {
    super("Cancer study not found: " + studyId);
    this.studyId = studyId;
  }

  public String studyId() {
    return studyId;
  }
}
