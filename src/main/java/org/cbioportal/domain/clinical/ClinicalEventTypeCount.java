package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalEventTypeCount(String eventType, int count) implements Serializable {}
