package org.cbioportal.domain.treatment;

import java.io.Serializable;
import java.util.List;

public record SampleTreatmentReport(
    int totalSampleCount,
    List<SampleTreatmentRow> sampleTreatments)
    implements Serializable {}