package org.cbioportal.domain.profile;

import java.util.Map;

public enum MolecularProfileSortField {
  MOLECULAR_PROFILE_ID("molecularProfileId", "genetic_profile.stable_id"),
  STUDY_ID("studyId", "cancer_study.cancer_study_identifier"),
  MOLECULAR_ALTERATION_TYPE("molecularAlterationType", "genetic_profile.genetic_alteration_type"),
  DATATYPE("datatype", "genetic_profile.datatype"),
  NAME("name", "genetic_profile.name"),
  DESCRIPTION("description", "genetic_profile.description"),
  SHOW_PROFILE_IN_ANALYSIS_TAB(
      "showProfileInAnalysisTab", "genetic_profile.show_profile_in_analysis_tab"),
  SORT_ORDER("sortOrder", "genetic_profile.sort_order");

  private static final Map<String, MolecularProfileSortField> BY_API_NAME =
      Map.of(
          "molecularProfileId", MOLECULAR_PROFILE_ID,
          "stableId", MOLECULAR_PROFILE_ID,
          "studyId", STUDY_ID,
          "cancerStudyIdentifier", STUDY_ID,
          "molecularAlterationType", MOLECULAR_ALTERATION_TYPE,
          "datatype", DATATYPE,
          "name", NAME,
          "description", DESCRIPTION,
          "showProfileInAnalysisTab", SHOW_PROFILE_IN_ANALYSIS_TAB,
          "sortOrder", SORT_ORDER);

  private final String apiName;
  private final String sqlColumn;

  MolecularProfileSortField(String apiName, String sqlColumn) {
    this.apiName = apiName;
    this.sqlColumn = sqlColumn;
  }

  public static String resolveSqlColumnOrDefault(String sortBy) {
    if (sortBy == null || sortBy.isBlank()) {
      return MOLECULAR_PROFILE_ID.sqlColumn;
    }
    MolecularProfileSortField matched = BY_API_NAME.get(sortBy);
    return matched != null ? matched.sqlColumn : MOLECULAR_PROFILE_ID.sqlColumn;
  }
}
