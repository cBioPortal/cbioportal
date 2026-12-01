package org.cbioportal.application.rest.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ClinicalData", description = "Represents clinical data")
public record ClinicalDataDTO(
    String uniqueSampleKey,
    String uniquePatientKey,
    String sampleId,
    String patientId,
    String studyId,
    ClinicalAttributeDTO clinicalAttribute,
    Boolean patientAttribute,
    String clinicalAttributeId,
    String value) {}
