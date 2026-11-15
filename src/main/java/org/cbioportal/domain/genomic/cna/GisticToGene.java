package org.cbioportal.domain.genomic.cna;

import java.io.Serializable;

public record GisticToGene(
    int gisticRoiId,
    int entrezGeneId,
    String hugoGeneSymbol)
    implements Serializable {}