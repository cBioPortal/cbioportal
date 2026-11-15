package org.cbioportal.domain.study;

import java.io.Serializable;

public record CancerType(
    String id,
    String name,
    String dedicatedColor,
    String shortName,
    String parent)
    implements Serializable {}