package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalEventData(
    int clinicalEventId,
    String key,
    String value)
    implements Serializable {}