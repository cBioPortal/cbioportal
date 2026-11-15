package org.cbioportal.domain.treatment;

import java.io.Serializable;
import java.util.Set;

public record SampleTreatmentRow(
    TemporalRelation time,
    String treatment,
    int count,
    Set<ClinicalEventSample> samples)
    implements Serializable {}