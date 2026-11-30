package org.cbioportal.domain.genomic.alteration.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;

public final class AlterationUtil {

  private AlterationUtil() {}

  public static List<AlterationCountByGene> combineAlterationCountsWithConflictingHugoSymbols(
      List<AlterationCountByGene> alterationCounts) {
    if (alterationCounts == null || alterationCounts.isEmpty()) {
      return List.of();
    }
    Map<String, AlterationCountByGene> bySymbol = new LinkedHashMap<>(alterationCounts.size());
    for (AlterationCountByGene item : alterationCounts) {
      bySymbol.merge(item.hugoGeneSymbol(), item, AlterationCountByGene::mergeCountsWith);
    }
    return List.copyOf(bySymbol.values());
  }
}
