package org.cbioportal.domain.cohort;

import java.io.Serializable;

public record CaseListDataCount(
    String label,
    String value,
    long count)
    implements Serializable {}