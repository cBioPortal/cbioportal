package org.cbioportal.domain.genomic.mutation;

import java.util.Map;

public enum MutationSortField {
  MOLECULAR_PROFILE_ID("molecularProfileId", "genetic_profile.stable_id"),
  SAMPLE_ID("sampleId", "sample.stable_id"),
  PATIENT_ID("patientId", "patient.stable_id"),
  ENTREZ_GENE_ID("entrezGeneId", "mutation.entrez_gene_id"),
  STUDY_ID("studyId", "cancer_study.cancer_study_identifier"),
  CHR("chr", "mutation_event.chr"),
  START_POSITION("startPosition", "mutation_event.start_position"),
  END_POSITION("endPosition", "mutation_event.end_position"),
  PROTEIN_CHANGE("proteinChange", "mutation_event.protein_change"),
  MUTATION_TYPE("mutationType", "mutation_event.mutation_type"),
  MUTATION_STATUS("mutationStatus", "mutation.mutation_status"),
  VALIDATION_STATUS("validationStatus", "mutation.validation_status");

  private static final Map<String, String> BY_API_NAME =
      Map.ofEntries(
          Map.entry("molecularProfileId", "genetic_profile.stable_id"),
          Map.entry("sampleId", "sample.stable_id"),
          Map.entry("patientId", "patient.stable_id"),
          Map.entry("entrezGeneId", "mutation.entrez_gene_id"),
          Map.entry("studyId", "cancer_study.cancer_study_identifier"),
          Map.entry("chr", "mutation_event.chr"),
          Map.entry("startPosition", "mutation_event.start_position"),
          Map.entry("endPosition", "mutation_event.end_position"),
          Map.entry("proteinChange", "mutation_event.protein_change"),
          Map.entry("mutationType", "mutation_event.mutation_type"),
          Map.entry("mutationStatus", "mutation.mutation_status"),
          Map.entry("validationStatus", "mutation.validation_status"));

  private final String apiName;
  private final String sqlColumn;

  MutationSortField(String apiName, String sqlColumn) {
    this.apiName = apiName;
    this.sqlColumn = sqlColumn;
  }

  public static String resolveSqlColumn(String sortBy) {
    return sortBy == null ? null : BY_API_NAME.get(sortBy);
  }
}
