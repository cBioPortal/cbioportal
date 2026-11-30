package org.cbioportal.domain.genomic.coexpression;

import java.io.Serializable;
import java.util.List;

public record CoExpressionFilter(
    List<String> sampleIds, String sampleListId, Integer entrezGeneId, String genesetId)
    implements Serializable {}
