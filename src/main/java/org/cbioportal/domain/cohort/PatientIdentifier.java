package org.cbioportal.domain.cohort;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record PatientIdentifier(String studyId, String patientId) implements Serializable {

  public String toCompositeClickHouseKey() {
    return studyId + "_" + patientId;
  }

  public String toColonCompositeKey() {
    return studyId + ":" + patientId;
  }

  public String uniquePatientKey() {
    return StudyTokenUtils.calculateBase64(patientId, studyId);
  }
}
