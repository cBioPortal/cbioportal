package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenomicDataBinCountFilter(
    List<GenomicDataBinFilter> genomicDataBinFilters, StudyViewFilter studyViewFilter)
    implements Serializable {}
