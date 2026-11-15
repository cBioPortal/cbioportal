package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;

public record SampleMutationCount(
    int entrezGeneId,
    String hugoGeneSymbol,
    int totalCount,
    int numberOfAlteredCases)
    implements Serializable {}