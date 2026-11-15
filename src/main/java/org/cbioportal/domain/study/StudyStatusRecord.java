package org.cbioportal.domain.study;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Compact, immutable security projection of a study used by Caffeine-cached authorization checks.
 */
public record StudyStatusRecord(
    String studyId,
    boolean publicStudy,
    String groups,
    int status,
    Set<String> normalizedGroups)
    implements Serializable {

  public StudyStatusRecord(String studyId, boolean publicStudy, String groups, int status) {
    this(
        studyId,
        publicStudy,
        groups,
        status,
        groups == null || groups.isBlank()
            ? Set.of()
            : Arrays.stream(groups.split(";"))
                .map(String::trim)
                .filter(g -> !g.isEmpty())
                .map(String::toUpperCase)
                .collect(Collectors.toUnmodifiableSet()));
  }
}