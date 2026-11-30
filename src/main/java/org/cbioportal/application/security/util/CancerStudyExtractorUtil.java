package org.cbioportal.application.security.util;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.cbioportal.application.security.StudySecurityMetadataCache;
import org.cbioportal.domain.common.StudyTokenUtils;

public final class CancerStudyExtractorUtil {

  private CancerStudyExtractorUtil() {}

  public static List<String> extractCancerStudyIdsFromSampleListIds(
      Collection<String> sampleListIds, StudySecurityMetadataCache metadataCache) {
    if (sampleListIds == null || sampleListIds.isEmpty()) {
      return List.of();
    }
    return sampleListIds.stream()
        .map(metadataCache::getStudyIdBySampleListId)
        .filter(Objects::nonNull)
        .distinct()
        .toList();
  }

  public static List<String> extractCancerStudyIdsFromUniqueKeys(Collection<String> uniqueKeys) {
    return StudyTokenUtils.extractUniqueStudyIds(uniqueKeys);
  }
}
