package org.cbioportal.domain.assay;

import java.io.Serializable;
import java.util.List;

public record GenericAssayDataCountItem(
    String stableId,
    List<GenericAssayDataCount> counts)
    implements Serializable {}