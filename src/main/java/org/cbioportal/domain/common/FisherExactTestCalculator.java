package org.cbioportal.domain.common;

/**
 * Stateless, zero-allocation two-tailed Fisher's exact test calculator using precomputed
 * log-factorials on primitive double arrays.
 */
public final class FisherExactTestCalculator {

  private static final int PRECOMPUTED_MAX = 65_536;
  private static final double[] LOG_FACTORIALS = new double[PRECOMPUTED_MAX + 1];

  static {
    LOG_FACTORIALS[0] = 0.0;
    for (int i = 1; i <= PRECOMPUTED_MAX; i++) {
      LOG_FACTORIALS[i] = LOG_FACTORIALS[i - 1] + Math.log(i);
    }
  }

  private FisherExactTestCalculator() {}

  public static double calculateTwoTailedPValue(int a, int b, int c, int d) {
    if (a < 0 || b < 0 || c < 0 || d < 0) {
      throw new IllegalArgumentException("Contingency table counts must be non-negative");
    }
    int row1 = a + b;
    int row2 = c + d;
    int col1 = a + c;
    int col2 = b + d;
    int total = row1 + row2;
    if (total == 0) {
      return 1.0;
    }

    int minA = Math.max(0, row1 + col1 - total);
    int maxA = Math.min(row1, col1);

    double cutoffLogProb = logHypergeometricProbability(a, row1, row2, col1, col2, total);
    double pValue = 0.0;

    for (int x = minA; x <= maxA; x++) {
      double logProb = logHypergeometricProbability(x, row1, row2, col1, col2, total);
      if (logProb <= cutoffLogProb + 1e-12) {
        pValue += Math.exp(logProb);
      }
    }
    return Math.min(1.0, pValue);
  }

  private static double logHypergeometricProbability(
      int x, int row1, int row2, int col1, int col2, int total) {
    int b = row1 - x;
    int c = col1 - x;
    int d = row2 - c;
    return (logFactorial(row1)
            + logFactorial(row2)
            + logFactorial(col1)
            + logFactorial(col2))
        - (logFactorial(total)
            + logFactorial(x)
            + logFactorial(b)
            + logFactorial(c)
            + logFactorial(d));
  }

  private static double logFactorial(int n) {
    if (n <= PRECOMPUTED_MAX) {
      return LOG_FACTORIALS[n];
    }
    double x = n + 1.0;
    return (x - 0.5) * Math.log(x) - x + 0.5 * Math.log(2.0 * Math.PI) + 1.0 / (12.0 * x);
  }
}