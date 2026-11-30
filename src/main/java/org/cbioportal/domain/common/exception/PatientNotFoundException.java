package org.cbioportal.domain.common.exception;

public final class PatientNotFoundException extends DomainNotFoundException {

  private final String studyId;
  private final String patientId;

  public PatientNotFoundException(String studyId, String patientId) {
    super("Patient not found: " + patientId + " in study: " + studyId);
    this.studyId = studyId;
    this.patientId = patientId;
  }

  public String studyId() {
    return studyId;
  }

  public String patientId() {
    return patientId;
  }
}
