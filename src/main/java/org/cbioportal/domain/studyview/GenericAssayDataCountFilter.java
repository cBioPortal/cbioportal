package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record GenericAssayDataCountFilter(
    List<GenericAssayDataFilter> genericAssayDataFilters,
    String profileType,
    StudyViewFilter studyViewFilter)
    implements Serializable {}
