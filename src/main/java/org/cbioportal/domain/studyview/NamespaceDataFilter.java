package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;

public record NamespaceDataFilter(
    String outerKey,
    String innerKey,
    List<List<DataFilterValue>> values)
    implements Serializable {}