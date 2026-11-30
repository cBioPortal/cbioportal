package org.cbioportal.application.rest.response;

public record PatientDTO(
    String patientId,
    String studyId,
    Object cancerStudy,
    Object study,
    String uniquePatientKey,
    String uniqueSampleKey) {
  // Convenience constructor for JdbcClient queries selecting basic fields
  public PatientDTO(String patientId, String studyId) {
    this(patientId, studyId, null, null, patientId, patientId);
  }
}
