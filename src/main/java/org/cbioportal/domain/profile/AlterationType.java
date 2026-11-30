package org.cbioportal.domain.profile;

public enum AlterationType {
  MUTATION_EXTENDED,
  MUTATION_UNCALLED,
  STRUCTURAL_VARIANT,
  COPY_NUMBER_ALTERATION,
  MRNA_EXPRESSION,
  MRNA_EXPRESSION_ZSCORES,
  PROTEIN_LEVEL,
  PROTEIN_ARRAY_PROTEIN_LEVEL,
  PROTEIN_ARRAY_PHOSPHORYLATION,
  METHYLATION,
  METHYLATION_BINARY,
  MICRORNA_EXPRESSION,
  GENESET_SCORE,
  GENERIC_ASSAY;

  public static AlterationType fromString(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (AlterationType type : values()) {
      if (type.name().equalsIgnoreCase(value)) {
        return type;
      }
    }
    return null;
  }
}
