package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenomicDataCountFilter(
    List<GenomicDataFilter> genomicDataFilters, StudyViewFilter studyViewFilter)
    implements Serializable {}
