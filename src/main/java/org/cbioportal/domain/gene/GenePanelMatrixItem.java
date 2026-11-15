package org.cbioportal.domain.gene;

import java.io.Serializable;

public record GenePanelMatrixItem(
    int rowKey,
    String sampleStableId,
    String geneticProfileStableId,
    String genePanelStableId)
    implements Serializable {}