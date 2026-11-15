package org.cbioportal.domain.gene;

import java.io.Serializable;

public record GenePanelMapping(
    String genePanelId,
    int entrezGeneId,
    String hugoGeneSymbol)
    implements Serializable {}