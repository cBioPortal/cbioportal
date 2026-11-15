package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;

public record MutationCountByPosition(
    int entrezGeneId,
    int proteinPosStart,
    int proteinPosEnd,
    int count)
    implements Serializable {}