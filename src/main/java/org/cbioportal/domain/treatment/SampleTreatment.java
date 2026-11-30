package org.cbioportal.domain.treatment;

import java.io.Serializable;
import java.util.List;

public record SampleTreatment(
    String treatment,
    int preSampleCount,
    int postSampleCount,
    List<ClinicalEventSample> preSamples,
    List<ClinicalEventSample> postSamples)
    implements Serializable {}
