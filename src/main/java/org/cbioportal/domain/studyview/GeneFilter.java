package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;
import java.util.Set;

public record GeneFilter(
    Set<String> molecularProfileIds,
    List<List<GeneFilterQuery>> geneQueries)
    implements Serializable {}