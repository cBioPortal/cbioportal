package org.cbioportal.domain.genomic.count;

import java.io.Serializable;
import java.util.List;

public record GenomicDataCountItem(
    String hugoGeneSymbol,
    String profileType,
    List<GenomicDataCount> counts)
    implements Serializable {}