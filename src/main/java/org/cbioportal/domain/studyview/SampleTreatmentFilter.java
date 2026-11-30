package org.cbioportal.domain.studyview;

import java.io.Serializable;
import org.cbioportal.domain.treatment.TemporalRelation;

public record SampleTreatmentFilter(String treatment, TemporalRelation time)
    implements Serializable {}
