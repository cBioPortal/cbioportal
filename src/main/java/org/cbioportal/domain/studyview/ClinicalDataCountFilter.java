package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record ClinicalDataCountFilter(
    List<ClinicalDataFilter> attributes, StudyViewFilter studyViewFilter) implements Serializable {}
