package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;

public record EntityToPanel(
    String entityUniqueId,
    String genePanelId,
    String geneticProfileId)
    implements Serializable {}