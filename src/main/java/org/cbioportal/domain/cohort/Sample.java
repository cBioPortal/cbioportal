package org.cbioportal.domain.cohort;

import java.io.Serializable;
import java.util.Objects;

public record Sample(
    int internalId,
    String sampleId,
    SampleType sampleType,
    int patientInternalId,
    String patientId,
    Patient patient,
    String studyId,
    boolean sequenced,
    boolean copyNumberSegmentPresent,
    String uniqueSampleKey,
    String uniquePatientKey)
    implements Serializable {

  public static Sample filteredIdOnly(
      int internalId, String sampleId, String patientId, String studyId) {
    return new Sample(
        internalId, sampleId, null, 0, patientId, null, studyId, false, false, null, null);
  }

  public static Sample idProjection(
      int internalId,
      String sampleId,
      String patientId,
      String studyId,
      String uniqueSampleKey,
      String uniquePatientKey) {
    return new Sample(
        internalId,
        sampleId,
        null,
        0,
        patientId,
        null,
        studyId,
        false,
        false,
        uniqueSampleKey,
        uniquePatientKey);
  }

  public static Sample summaryProjection(
      int internalId,
      String sampleId,
      String sampleType,
      int patientInternalId,
      String patientId,
      String studyId,
      String uniqueSampleKey,
      String uniquePatientKey) {
    return new Sample(
        internalId,
        sampleId,
        SampleType.fromString(sampleType),
        patientInternalId,
        patientId,
        null,
        studyId,
        false,
        false,
        uniqueSampleKey,
        uniquePatientKey);
  }

  public static Sample detailedProjection(
      int internalId,
      String sampleId,
      String sampleType,
      int patientInternalId,
      String patientId,
      Patient patient,
      String studyId,
      boolean sequenced,
      boolean copyNumberSegmentPresent,
      String uniqueSampleKey,
      String uniquePatientKey) {
    return new Sample(
        internalId,
        sampleId,
        SampleType.fromString(sampleType),
        patientInternalId,
        patientId,
        patient,
        studyId,
        sequenced,
        copyNumberSegmentPresent,
        uniqueSampleKey,
        uniquePatientKey);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Sample other)) return false;
    return Objects.equals(sampleId, other.sampleId) && Objects.equals(studyId, other.studyId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(sampleId, studyId);
  }
}
