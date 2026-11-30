package org.cbioportal.domain.treatment;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record ClinicalEventSample(
    String sampleId,
    String patientId,
    int timeTaken,
    String studyId,
    String uniqueSampleKey,
    String uniquePatientKey)
    implements Serializable {

  public static ClinicalEventSample of(
      String sampleId, String patientId, int timeTaken, String studyId) {
    return new ClinicalEventSample(
        sampleId,
        patientId,
        timeTaken,
        studyId,
        StudyTokenUtils.calculateBase64(sampleId, studyId),
        StudyTokenUtils.calculateBase64(patientId, studyId));
  }
}
