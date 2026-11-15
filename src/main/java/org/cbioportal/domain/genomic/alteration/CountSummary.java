package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;

public record CountSummary(
    String name,
    int alteredCount,
    int profiledCount)
    implements Serializable {}