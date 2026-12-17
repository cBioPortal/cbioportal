package org.cbioportal.domain.alteration.util;

import java.math.BigDecimal;
import java.util.List;
import org.apache.commons.math3.stat.inference.ChiSquareTest;
import org.cbioportal.legacy.model.AlterationEnrichment;
import org.cbioportal.legacy.model.CountSummary;
import org.cbioportal.legacy.service.util.FisherExactTestCalculator;

public abstract class AlterationEnrichmentScoreUtil {

  private AlterationEnrichmentScoreUtil() {}

  /**
   * @return the p-value, or null when no test can be run (fewer than two profiled groups, or a
   *     group with more altered than profiled cases)
   */
  public static BigDecimal calculateEnrichmentScore(AlterationEnrichment alterationEnrichment) {
    // stays null when no test is run: 0 would report the gene as maximally significant
    Double pValue = null;

    List<CountSummary> counts = alterationEnrichment.getCounts();
    List<CountSummary> filteredCounts =
        counts.stream().filter(groupCaseCount -> groupCaseCount.getProfiledCount() > 0).toList();

    // groups where number of altered cases is greater than profiled cases.
    // This is a temporary fix for https://github.com/cBioPortal/cbioportal/issues/7274
    // and https://github.com/cBioPortal/cbioportal/issues/7418
    long invalidDataGroups =
        filteredCounts.stream()
            .filter(
                groupCasesCount ->
                    groupCasesCount.getAlteredCount() > groupCasesCount.getProfiledCount())
            .count();

    // calculate p-value only if more than one group have profile cases count
    // greater than 0
    if (filteredCounts.size() > 1 && invalidDataGroups == 0) {
      // only the profiled groups take part in the test: a group without profiled cases would be an
      // empty row, which turns the Chi-Square test into NaN
      // if two groups are profiled do Fisher Exact test else do Chi-Square test
      if (filteredCounts.size() == 2) {
        int alteredInNoneCount =
            filteredCounts.get(1).getProfiledCount() - filteredCounts.get(1).getAlteredCount();
        int alteredOnlyInQueryGenesCount =
            filteredCounts.get(0).getProfiledCount() - filteredCounts.get(0).getAlteredCount();

        var fisherExactTestCalculator = new FisherExactTestCalculator();
        pValue =
            fisherExactTestCalculator.getTwoTailedPValue(
                alteredInNoneCount,
                filteredCounts.get(1).getAlteredCount(),
                alteredOnlyInQueryGenesCount,
                filteredCounts.get(0).getAlteredCount());
      } else {
        long[][] array =
            filteredCounts.stream()
                .map(
                    count ->
                        new long[] {
                          count.getAlteredCount(),
                          count.getProfiledCount() - count.getAlteredCount(),
                        })
                .toArray(long[][]::new);

        ChiSquareTest chiSquareTest = new ChiSquareTest();
        pValue = chiSquareTest.chiSquareTest(array);

        // set p-value to 1 when the cases in all groups are altered
        if (Double.isNaN(pValue)) {
          pValue = 1.0;
        }
      }
    }
    return pValue == null ? null : BigDecimal.valueOf(pValue);
  }
}
