package org.cbioportal.domain.clinical;

import java.io.Serializable;
import java.util.List;

public record ClinicalEvent(
    int clinicalEventId,
    String eventType,
    String patientId,
    String studyId,
    String uniqueSampleKey,
    Integer startDate,
    Integer stopDate,
    List<ClinicalEventData> attributes)
    implements Serializable {

  public static ClinicalEvent idOnly(
      int clinicalEventId, String eventType, String patientId, String studyId) {
    return new ClinicalEvent(
        clinicalEventId, eventType, patientId, studyId, null, null, null, List.of());
  }

  public static ClinicalEvent summary(
      int clinicalEventId,
      String eventType,
      String patientId,
      String studyId,
      Integer startDate,
      Integer stopDate) {
    return new ClinicalEvent(
        clinicalEventId, eventType, patientId, studyId, null, startDate, stopDate, List.of());
  }

  public ClinicalEvent withAttributes(List<ClinicalEventData> attachedAttributes) {
    return new ClinicalEvent(
        clinicalEventId,
        eventType,
        patientId,
        studyId,
        uniqueSampleKey,
        startDate,
        stopDate,
        attachedAttributes == null ? List.of() : List.copyOf(attachedAttributes));
  }
}
