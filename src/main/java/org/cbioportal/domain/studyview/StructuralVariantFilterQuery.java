package org.cbioportal.domain.studyview;

import java.io.Serializable;

public record StructuralVariantFilterQuery(
    StructuralVariantGeneSubQuery gene1Query,
    StructuralVariantGeneSubQuery gene2Query,
    boolean includeDriver,
    boolean includeVUS,
    boolean includeUnknownOncogenicity,
    SelectionCriteria<String> tiersSelect,
    boolean includeUnknownTier,
    boolean includeGermline,
    boolean includeSomatic,
    boolean includeUnknownStatus)
    implements Serializable {}
