package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record MutationDataFilter(
    String hugoGeneSymbol,
    String profileType,
    MutationFilterCategorization categorization,
    List<List<DataFilterValue>> values)
    implements Serializable {}
