package org.cbioportal.domain.study;

import java.io.Serializable;
import java.time.Instant;

public record Study(
    int cancerStudyId,
    String studyId,
    String typeOfCancerId,
    String name,
    String description,
    boolean publicStudy,
    String pmid,
    String citation,
    String groups,
    int status,
    Instant importDate,
    String referenceGenome)
    implements Serializable {}
