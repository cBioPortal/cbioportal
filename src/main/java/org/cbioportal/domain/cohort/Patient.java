package org.cbioportal.domain.cohort;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.cbioportal.domain.study.CancerStudyMetadata;

public record Patient(
    int internalId,
    String patientId,
    int cancerStudyId,
    String studyId,
    String uniquePatientKey,
    CancerStudyMetadata cancerStudy)
    implements Serializable {

  public static Patient summary(
      int internalId, String patientId, int cancerStudyId, String studyId) {
    return new Patient(
        internalId,
        patientId,
        cancerStudyId,
        studyId,
        StudyTokenUtils.calculateBase64(patientId, studyId),
        null);
  }

  public static Patient detailed(
      int internalId,
      String patientId,
      int cancerStudyId,
      String studyId,
      CancerStudyMetadata cancerStudy) {
    return new Patient(
        internalId,
        patientId,
        cancerStudyId,
        studyId,
        StudyTokenUtils.calculateBase64(patientId, studyId),
        cancerStudy);
  }
}
