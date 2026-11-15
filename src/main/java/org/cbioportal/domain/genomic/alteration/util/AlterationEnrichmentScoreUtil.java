package org.cbioportal.domain.genomic.alteration.util;

import java.util.List;
import org.apache.commons.math3.stat.inference.ChiSquareTest;
import org.cbioportal.domain.common.FisherExactTestCalculator;
import org.cbioportal.domain.genomic.alteration.AlterationEnrichment;
import org.cbioportal.domain.genomic.alteration.CountSummary;

public final class AlterationEnrichmentScoreUtil {

  private AlterationEnrichmentScoreUtil() {}

  public static double calculateEnrichmentScore(AlterationEnrichment alterationEnrichment) {
    List<CountSummary> counts = alterationEnrichment.counts();
    if (counts == null || counts.isEmpty()) {
      return 0.0;
    }

    List<CountSummary> filteredCounts =
        counts.stream().filter(c -> c.profiledCount() > 0).toList();

    boolean hasInvalidGroup =
        filteredCounts.stream().anyMatch(c -> c.alteredCount() > c.profiledCount());

    if (filteredCounts.size() <= 1 || hasInvalidGroup) {
      return 0.0;
    }

    if (counts.size() == 2) {
      int alteredInNoneCount = counts.get(1).profiledCount() - counts.get(1).alteredCount();
      int alteredOnlyInQueryGenesCount =
          counts.get(0).profiledCount() - counts.get(0).alteredCount();
      return FisherExactTestCalculator.calculateTwoTailedPValue(
          alteredInNoneCount,
          counts.get(1).alteredCount(),
          alteredOnlyInQueryGenesCount,
          counts.get(0).alteredCount());
    }

    long[][] contingency =
        counts.stream()
            .map(
                c ->
                    new long[] {
                      c.alteredCount(), (long) c.profiledCount() - c.alteredCount()
                    })
            .toArray(long[][]::new);

    ChiSquareTest chiSquareTest = new ChiSquareTest();
    double pValue = chiSquareTest.chiSquareTest(contingency);
    return Double.isNaN(pValue) ? 1.0 : pValue;
  }
}