package org.cbioportal.domain.clinical;

import java.io.Serializable;
import java.util.List;
import org.cbioportal.domain.cohort.SampleIdentifier;

public record CohortGroup(
    String name,
    List<SampleIdentifier> sampleIdentifiers)
    implements Serializable {}