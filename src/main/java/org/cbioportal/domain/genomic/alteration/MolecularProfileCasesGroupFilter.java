package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;
import java.util.List;

public record MolecularProfileCasesGroupFilter(
    String name, List<MolecularProfileCaseIdentifier> molecularProfileCaseIdentifiers)
    implements Serializable {}
