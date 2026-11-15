package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;
import java.util.Set;

public record StudyViewStructuralVariantFilter(
    Set<String> molecularProfileIds,
    List<List<StructuralVariantFilterQuery>> structVarQueries)
    implements Serializable {}