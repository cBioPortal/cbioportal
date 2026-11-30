package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalAttribute(
    String attrId,
    String displayName,
    String description,
    String datatype,
    boolean patientAttribute,
    String priority,
    int cancerStudyId,
    String studyId)
    implements Serializable {

  public static ClinicalAttribute idOnly(
      String attrId, String datatype, boolean patientAttribute, String studyId) {
    return new ClinicalAttribute(attrId, null, null, datatype, patientAttribute, null, 0, studyId);
  }
}
