package org.cbioportal.domain.clinical;

import java.io.Serializable;

public record ClinicalDataEnrichment(
    ClinicalAttribute clinicalAttribute,
    double score,
    EnrichmentTestMethod method,
    double pValue)
    implements Serializable {}