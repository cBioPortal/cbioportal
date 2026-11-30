package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record ClinicalDataBinCountFilter(
    List<ClinicalDataBinFilter> attributes, StudyViewFilter studyViewFilter)
    implements Serializable {}
