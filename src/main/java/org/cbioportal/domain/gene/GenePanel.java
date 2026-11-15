package org.cbioportal.domain.gene;

import java.io.Serializable;
import java.util.List;

public record GenePanel(
    int internalId,
    String genePanelId,
    String description,
    List<GenePanelMapping> genes)
    implements Serializable {}