package org.cbioportal.domain.gene;

import java.io.Serializable;

public record GeneAlias(int entrezGeneId, String geneAlias) implements Serializable {}
