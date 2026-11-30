package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;
import java.util.List;
import org.cbioportal.domain.studyview.AlterationFilter;

public record MolecularProfileCasesGroupAndAlterationTypeFilter(
    AlterationFilter alterationEventTypes,
    List<MolecularProfileCasesGroupFilter> molecularProfileCasesGroupFilter)
    implements Serializable {}
