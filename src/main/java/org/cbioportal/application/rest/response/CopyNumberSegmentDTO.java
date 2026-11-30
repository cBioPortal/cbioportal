package org.cbioportal.application.rest.response;

public record CopyNumberSegmentDTO(
    String studyId,
    String patientId,
    String sampleId,
    String chromosome,
    Long start,
    Long end,
    Double segmentMean,
    Integer numberOfProbes) {}
