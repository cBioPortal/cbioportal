package org.cbioportal.domain.clinical_data_enrichment.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.clinical_attributes.ClinicalAttribute;
import org.cbioportal.domain.clinical_data_enrichment.ClinicalDataEnrichment;
import org.cbioportal.domain.clinical_data_enrichment.EnrichmentTestMethod;
import org.junit.jupiter.api.Test;

class ClinicalDataEnrichmentUtilTest {

  // AGE_AT_DX values for two groups with exactly balanced rank sums, causing Kruskal-Wallis H
  // to be ~0 (slightly negative in floating point) so Datumbox's chi-square CDF throws
  // "The x parameter must be positive."
  private static final List<Double> LYMPHOID_AGES_AT_DX =
      Arrays.stream(
              new int[] {
                1346, 5895, 2917, 991, 987, 3664, 1222, 977, 2141, 1281,
                1356, 3636, 328, 4653, 1380, 5866, 1201, 2929, 1553, 1707,
                4121, 1754, 2356, 2381, 1906, 1864, 1050, 1398, 1276, 4632,
                1013, 7814, 1603, 3842, 3131, 4265, 890, 5451, 9, 395,
                926, 1484, 1359, 2289, 3331, 5754, 1132, 792, 1654, 3575,
                872, 133, 4145, 685
              })
          .asDoubleStream()
          .boxed()
          .toList();

  private static final List<Double> MYELOID_AGES_AT_DX =
      Arrays.stream(new int[] {160, 4531, 6056, 720, 2657, 1476, 1841, 878, 6234, 4953, 1157, 349})
          .asDoubleStream()
          .boxed()
          .toList();

  @Test
  void performKruskalWallisTestWhenStatisticIsZero() {
    ClinicalAttribute ageAttribute =
        new ClinicalAttribute(
            "AGE_AT_DX", "Age at Diagnosis", "Age at Diagnosis", "NUMBER", true, "200", 1, "study");

    List<Map<String, List<Double>>> dataByGroupAndAttribute =
        List.of(Map.of("AGE_AT_DX", LYMPHOID_AGES_AT_DX), Map.of("AGE_AT_DX", MYELOID_AGES_AT_DX));

    // Must not throw. Two groups with no difference report p = 1.0 with score 0.
    List<ClinicalDataEnrichment> enrichments =
        ClinicalDataEnrichmentUtil.performKruskalWallisTest(
            List.of(ageAttribute), dataByGroupAndAttribute);

    assertEquals(1, enrichments.size());
    assertEquals(0, new BigDecimal("1.0").compareTo(enrichments.get(0).pValue()));
    assertEquals(0, BigDecimal.ZERO.compareTo(enrichments.get(0).score()));
    assertEquals(EnrichmentTestMethod.WILCOXON, enrichments.get(0).method());
  }
}
