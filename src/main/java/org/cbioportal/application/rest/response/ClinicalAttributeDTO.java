package org.cbioportal.application.rest.response;

public record ClinicalAttributeDTO(
    String clinicalAttributeId,
    String studyId,
    String displayName,
    String description,
    String datatype,
    Boolean patientAttribute,
    String priority) {}
