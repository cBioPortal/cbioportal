package org.cbioportal.domain.clinical;

public enum EnrichmentTestMethod {
  KRUSKAL_WALLIS("Kruskal Wallis Test"),
  WILCOXON("Wilcoxon Test"),
  CHI_SQUARED("Chi-squared Test");

  private final String displayName;

  EnrichmentTestMethod(String displayName) {
    this.displayName = displayName;
  }

  public String displayName() {
    return displayName;
  }

  public static EnrichmentTestMethod fromDisplayName(String displayName) {
    if (displayName != null) {
      for (EnrichmentTestMethod method : values()) {
        if (method.displayName.equals(displayName)) {
          return method;
        }
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return displayName;
  }
}
