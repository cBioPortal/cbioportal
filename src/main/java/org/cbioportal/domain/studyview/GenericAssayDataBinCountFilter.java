package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenericAssayDataBinCountFilter(
    List<GenericAssayDataBinFilter> genericAssayDataBinFilters, StudyViewFilter studyViewFilter)
    implements Serializable {}
