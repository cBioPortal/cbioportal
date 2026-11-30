package org.cbioportal.domain.assay;

import java.io.Serializable;
import java.util.List;

public record GenericAssayMetaFilter(
    List<String> molecularProfileIds, List<String> genericAssayStableIds) implements Serializable {}
