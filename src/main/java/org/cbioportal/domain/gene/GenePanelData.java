package org.cbioportal.domain.gene;

import java.io.Serializable;

public record GenePanelData(
    String genePanelId,
    String sampleId,
    String patientId,
    String studyId,
    String molecularProfileId,
    boolean profiled)
    implements Serializable {}
