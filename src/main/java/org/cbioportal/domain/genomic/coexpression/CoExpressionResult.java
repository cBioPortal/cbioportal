package org.cbioportal.domain.genomic.coexpression;

import java.io.Serializable;

public record CoExpressionResult(
    int entrezGeneId,
    Double spearmansCorrelation,
    int numSamples)
    implements Serializable {}