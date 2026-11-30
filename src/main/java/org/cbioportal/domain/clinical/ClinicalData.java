package org.cbioportal.domain.clinical;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record ClinicalData(
    int internalId,
    String sampleId,
    String patientId,
    String studyId,
    String attrId,
    String attrValue,
    ClinicalAttribute clinicalAttribute)
    implements Serializable {

  public static ClinicalData idOnly(
      int internalId, String sampleId, String patientId, String studyId, String attrId) {
    return new ClinicalData(internalId, sampleId, patientId, studyId, attrId, null, null);
  }

  public static ClinicalData summary(
      int internalId,
      String sampleId,
      String patientId,
      String studyId,
      String attrId,
      String attrValue) {
    return new ClinicalData(internalId, sampleId, patientId, studyId, attrId, attrValue, null);
  }

  public String uniqueSampleKey() {
    return sampleId != null ? StudyTokenUtils.calculateBase64(sampleId, studyId) : null;
  }

  public String uniquePatientKey() {
    return patientId != null ? StudyTokenUtils.calculateBase64(patientId, studyId) : null;
  }
}
