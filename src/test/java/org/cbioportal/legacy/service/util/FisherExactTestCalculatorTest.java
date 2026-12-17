/*
 * Copyright (c) 2026 Memorial Sloan Kettering Cancer Center.
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cbioportal.legacy.service.util;

import java.math.BigDecimal;
import org.junit.Assert;
import org.junit.Test;

public class FisherExactTestCalculatorTest {

  private final FisherExactTestCalculator calculator = new FisherExactTestCalculator();

  @Test
  public void calcqValueKeepsPrecisionForPValuesWithFewDecimals() {
    BigDecimal[] pValues = {
      new BigDecimal("0.001"),
      new BigDecimal("0.002"),
      new BigDecimal("0.01"),
      new BigDecimal("0.9")
    };

    BigDecimal[] qValues = calculator.calcqValue(pValues);

    // Benjamini-Hochberg: q(i) = min over j >= i of p(j) * n / j
    assertClose(0.004, qValues[0]);
    assertClose(0.004, qValues[1]);
    assertClose(0.01 * 4 / 3, qValues[2]);
    assertClose(0.9, qValues[3]);
  }

  @Test
  public void calcqValueReturnsPValueForSingleTest() {
    BigDecimal[] qValues = calculator.calcqValue(new BigDecimal[] {new BigDecimal("0.03")});

    assertClose(0.03, qValues[0]);
  }

  private static void assertClose(double expected, BigDecimal actual) {
    Assert.assertEquals(expected, actual.doubleValue(), 1e-12);
  }
}
