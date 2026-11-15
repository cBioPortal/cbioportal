package org.cbioportal.domain.clinical;

import java.io.Serializable;
import java.util.List;

/**
 * Pure domain replacement for org.cbioportal.legacy.web.parameter.GroupFilter.
 */
public record GroupFilter(List<CohortGroup> groups) implements Serializable {}