package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;

public record MolecularProfileCaseIdentifier(
    String molecularProfileId,
    String caseId)
    implements Serializable {}