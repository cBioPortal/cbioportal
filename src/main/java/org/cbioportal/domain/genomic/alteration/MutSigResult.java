package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;

public record MutSigResult(
    int entrezGeneId,
    int cancerStudyId,
    String studyId,
    String hugoGeneSymbol,
    int rank,
    int numBasesCovered,
    int numMutations,
    double pValue,
    double qValue)
    implements Serializable {}
