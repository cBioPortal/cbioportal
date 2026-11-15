package org.cbioportal.domain.study;

import java.util.Map;

/**
 * Whitelist of legal ORDER BY columns for ClickHouse study queries (Invariant 6).
 */
public enum StudySortField {
  STUDY_ID("studyId", "cs.cancer_study_identifier"),
  CANCER_STUDY_IDENTIFIER("cancerStudyIdentifier", "cs.cancer_study_identifier"),
  NAME("name", "cs.name"),
  DESCRIPTION("description", "cs.description"),
  TYPE_OF_CANCER_ID("typeOfCancerId", "cs.type_of_cancer_id"),
  ALL_SAMPLE_COUNT("allSampleCount", "allSampleCount"),
  IMPORT_DATE("importDate", "cs.import_date"),
  PUBLIC_STUDY("publicStudy", "cs.public"),
  PMID("pmid", "cs.pmid"),
  CITATION("citation", "cs.citation"),
  REFERENCE_GENOME("referenceGenome", "reference_genome.name");

  private static final Map<String, StudySortField> BY_API_NAME =
      Map.ofEntries(
          Map.entry("studyId", STUDY_ID),
          Map.entry("cancerStudyIdentifier", CANCER_STUDY_IDENTIFIER),
          Map.entry("name", NAME),
          Map.entry("description", DESCRIPTION),
          Map.entry("typeOfCancerId", TYPE_OF_CANCER_ID),
          Map.entry("allSampleCount", ALL_SAMPLE_COUNT),
          Map.entry("importDate", IMPORT_DATE),
          Map.entry("publicStudy", PUBLIC_STUDY),
          Map.entry("pmid", PMID),
          Map.entry("citation", CITATION),
          Map.entry("referenceGenome", REFERENCE_GENOME));

  private final String apiName;
  private final String sqlColumn;

  StudySortField(String apiName, String sqlColumn) {
    this.apiName = apiName;
    this.sqlColumn = sqlColumn;
  }

  public String apiName() {
    return apiName;
  }

  public String sqlColumn() {
    return sqlColumn;
  }

  public static String resolveSqlColumnOrDefault(String requestedField) {
    if (requestedField == null || requestedField.isBlank()) {
      return NAME.sqlColumn;
    }
    StudySortField matched = BY_API_NAME.get(requestedField);
    return matched != null ? matched.sqlColumn : NAME.sqlColumn;
  }
}