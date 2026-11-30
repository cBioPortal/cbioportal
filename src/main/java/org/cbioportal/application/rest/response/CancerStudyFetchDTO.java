package org.cbioportal.application.rest.response;

import java.util.Map;

public record CancerStudyFetchDTO(
    String studyId,
    Integer cancerStudyId,
    String cancerTypeId,
    Map<String, String> cancerType,
    String name,
    String shortName,
    String description,
    Boolean publicStudy,
    String pmid,
    String citation,
    String groups,
    Integer status,
    String importDate,
    String referenceGenome,
    Integer allSampleCount,
    Integer sequencedSampleCount,
    Integer cnaSampleCount,
    Integer mrnaRnaSeqSampleCount,
    Integer mrnaRnaSeqV2SampleCount,
    Integer mrnaMicroarraySampleCount,
    Integer miRnaSampleCount,
    Integer methylationHm27SampleCount,
    Integer rppaSampleCount,
    Integer massSpectrometrySampleCount,
    Integer completeSampleCount,
    Integer structuralVariantSampleCount,
    Boolean readPermission) {}
