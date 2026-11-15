package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalDataCount(
    String attributeId,
    String value,
    int count)
    implements Serializable {}