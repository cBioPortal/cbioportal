package org.cbioportal.domain.study;

import java.io.Serializable;

public record ReferenceGenome(
    int referenceGenomeId,
    String name,
    String species,
    String version,
    long buildName)
    implements Serializable {}