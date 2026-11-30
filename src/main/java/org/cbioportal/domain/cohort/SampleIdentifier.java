package org.cbioportal.domain.cohort;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record SampleIdentifier(String studyId, String sampleId) implements Serializable {

  public String toCompositeClickHouseKey() {
    return studyId + "_" + sampleId;
  }

  public String toColonCompositeKey() {
    return studyId + ":" + sampleId;
  }

  public String uniqueSampleKey() {
    return StudyTokenUtils.calculateBase64(sampleId, studyId);
  }
}
