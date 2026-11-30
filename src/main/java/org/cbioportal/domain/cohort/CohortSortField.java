package org.cbioportal.domain.cohort;

import java.util.Map;

public enum CohortSortField {
  SAMPLE_ID("sampleId", "sample_stable_id"),
  STABLE_ID("stableId", "sample_stable_id"),
  PATIENT_ID("patientId", "patient_stable_id"),
  STUDY_ID("studyId", "sample_derived.cancer_study_identifier"),
  SAMPLE_TYPE("sampleType", "sample_type"),
  PATIENT_STABLE_ID("patientStableId", "patient.stable_id"),
  PATIENT_STUDY_ID("cancerStudyIdentifier", "cancer_study.cancer_study_identifier"),
  SAMPLE_LIST_ID("sampleListId", "sample_list.stable_id"),
  SAMPLE_LIST_NAME("name", "sample_list.name"),
  SAMPLE_LIST_CATEGORY("category", "sample_list.category");

  private static final Map<String, String> SAMPLE_SORT_MAP =
      Map.of(
          "sampleId", "sample_stable_id",
          "stableId", "sample_stable_id",
          "patientId", "patient_stable_id",
          "patientStableId", "patient_stable_id",
          "studyId", "sample_derived.cancer_study_identifier",
          "cancerStudyId", "sample_derived.cancer_study_identifier",
          "cancerStudyIdentifier", "sample_derived.cancer_study_identifier",
          "sampleType", "sample_type");

  private static final Map<String, String> PATIENT_SORT_MAP =
      Map.of(
          "patientId", "patient.stable_id",
          "stableId", "patient.stable_id",
          "studyId", "cancer_study.cancer_study_identifier",
          "cancerStudyIdentifier", "cancer_study.cancer_study_identifier");

  private static final Map<String, String> SAMPLE_LIST_SORT_MAP =
      Map.of(
          "sampleListId", "sample_list.stable_id",
          "stableId", "sample_list.stable_id",
          "name", "sample_list.name",
          "description", "sample_list.description",
          "category", "sample_list.category",
          "studyId", "cancer_study.cancer_study_identifier");

  private final String apiName;
  private final String sqlColumn;

  CohortSortField(String apiName, String sqlColumn) {
    this.apiName = apiName;
    this.sqlColumn = sqlColumn;
  }

  public static String resolveSampleSortColumn(String sortBy) {
    return sortBy == null
        ? "sample_stable_id"
        : SAMPLE_SORT_MAP.getOrDefault(sortBy, "sample_stable_id");
  }

  public static String resolvePatientSortColumn(String sortBy) {
    return sortBy == null
        ? "patient.stable_id"
        : PATIENT_SORT_MAP.getOrDefault(sortBy, "patient.stable_id");
  }

  public static String resolveSampleListSortColumn(String sortBy) {
    return sortBy == null
        ? "sample_list.stable_id"
        : SAMPLE_LIST_SORT_MAP.getOrDefault(sortBy, "sample_list.stable_id");
  }
}
