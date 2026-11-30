package org.cbioportal.domain.genomic.cna;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record CopyNumberSegment(
    String segId,
    int cancerStudyId,
    String studyId,
    int sampleInternalId,
    String patientId,
    String sampleId,
    String uniqueSampleKey,
    String uniquePatientKey,
    String chr,
    long start,
    long end,
    int numProbes,
    double segmentMean)
    implements Serializable {

  public static CopyNumberSegment of(
      String segId,
      int cancerStudyId,
      String studyId,
      int sampleInternalId,
      String patientId,
      String sampleId,
      String chr,
      long start,
      long end,
      int numProbes,
      double segmentMean) {
    return new CopyNumberSegment(
        segId,
        cancerStudyId,
        studyId,
        sampleInternalId,
        patientId,
        sampleId,
        StudyTokenUtils.calculateBase64(sampleId, studyId),
        StudyTokenUtils.calculateBase64(patientId, studyId),
        chr,
        start,
        end,
        numProbes,
        segmentMean);
  }
}
