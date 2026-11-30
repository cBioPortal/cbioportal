package org.cbioportal.application.rest.response;

public record MolecularProfileDTO(
    String molecularProfileId,
    String studyId,
    String molecularAlterationType,
    String datatype,
    String name,
    String description,
    Boolean showProfileInAnalysisTab,
    Boolean patientLevel,
    Double pivotThreshold,
    Integer sortOrder,
    Object study) {
  public MolecularProfileDTO(
      String molecularProfileId,
      String studyId,
      String molecularAlterationType,
      String datatype,
      String name,
      String description,
      Boolean showProfileInAnalysisTab,
      Boolean patientLevel) {
    this(
        molecularProfileId,
        studyId,
        molecularAlterationType,
        datatype,
        name,
        description,
        showProfileInAnalysisTab,
        patientLevel,
        null,
        null,
        null);
  }
}
