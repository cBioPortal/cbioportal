package org.cbioportal.domain.studyview;

import java.io.Serializable;

public record CustomSampleIdentifier(
    String sampleId,
    String studyId,
    boolean isFilteredOut)
    implements Serializable {

  public String uniqueSampleId() {
    if (studyId == null || sampleId == null) {
      return null;
    }
    return studyId + "_" + sampleId;
  }
}