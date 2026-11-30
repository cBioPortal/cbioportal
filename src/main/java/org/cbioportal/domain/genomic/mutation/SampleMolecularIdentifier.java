package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;

public record SampleMolecularIdentifier(String molecularProfileId, String sampleId)
    implements Serializable {}
