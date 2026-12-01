package org.cbioportal.application.rest.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.cbioportal.domain.clinical.ClinicalEventData;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ClinicalEvent", description = "Represents a clinical event")
public record ClinicalEventDTO(
    String studyId,
    String patientId,
    String uniquePatientKey,
    String eventType,
    Integer startNumberOfDaysSinceDiagnosis,
    Integer endNumberOfDaysSinceDiagnosis,
    List<ClinicalEventData> attributes) {}
