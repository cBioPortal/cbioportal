package org.cbioportal.domain.study;

import java.io.Serializable;

public record ResourceCount(
    String resourceId,
    String displayName,
    String description,
    String resourceType,
    String priority,
    boolean openByDefault,
    String cancerStudyIdentifier,
    String customMetaData,
    int sampleCount,
    int patientCount)
    implements Serializable {}
