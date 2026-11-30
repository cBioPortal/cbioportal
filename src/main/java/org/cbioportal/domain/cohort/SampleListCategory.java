package org.cbioportal.domain.cohort;

public enum SampleListCategory {
  ALL_CASES_IN_STUDY("all_cases_in_study"),
  ALL_CASES_WITH_MUTATION_DATA("all_cases_with_mutation_data"),
  ALL_CASES_WITH_CNA_DATA("all_cases_with_cna_data"),
  ALL_CASES_WITH_LOG2_CNA_DATA("all_cases_with_log2_cna_data"),
  ALL_CASES_WITH_METHYLATION_DATA("all_cases_with_methylation_data"),
  ALL_CASES_WITH_MRNA_ARRAY_DATA("all_cases_with_mrna_array_data"),
  ALL_CASES_WITH_MRNA_RNA_SEQ_DATA("all_cases_with_mrna_rna_seq_data"),
  ALL_CASES_WITH_RPPA_DATA("all_cases_with_rppa_data"),
  ALL_CASES_WITH_MICRORNA_DATA("all_cases_with_microrna_data"),
  ALL_CASES_WITH_MUTATION_AND_CNA_DATA("all_cases_with_mutation_and_cna_data"),
  ALL_CASES_WITH_MUTATION_AND_CNA_AND_MRNA_DATA("all_cases_with_mutation_and_cna_and_mrna_data"),
  ALL_CASES_WITH_GSVA_DATA("all_cases_with_gsva_data"),
  ALL_CASES_WITH_SV_DATA("all_cases_with_sv_data"),
  ALL_CASES_WITH_GENERIC_ASSAY_DATA("all_cases_with_generic_assay_data"),
  OTHER("other");

  private final String dbCategory;

  SampleListCategory(String dbCategory) {
    this.dbCategory = dbCategory;
  }

  public String dbCategory() {
    return dbCategory;
  }

  public static SampleListCategory fromString(String value) {
    if (value == null || value.isBlank()) {
      return OTHER;
    }
    for (SampleListCategory cat : values()) {
      if (cat.dbCategory.equalsIgnoreCase(value) || cat.name().equalsIgnoreCase(value)) {
        return cat;
      }
    }
    return OTHER;
  }
}
