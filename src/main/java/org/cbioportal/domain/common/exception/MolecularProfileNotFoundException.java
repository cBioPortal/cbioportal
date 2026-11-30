package org.cbioportal.domain.common.exception;

public final class MolecularProfileNotFoundException extends DomainNotFoundException {

  private final String molecularProfileId;

  public MolecularProfileNotFoundException(String molecularProfileId) {
    super("Molecular profile not found: " + molecularProfileId);
    this.molecularProfileId = molecularProfileId;
  }

  public String molecularProfileId() {
    return molecularProfileId;
  }
}
