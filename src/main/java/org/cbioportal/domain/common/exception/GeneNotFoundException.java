package org.cbioportal.domain.common.exception;

public final class GeneNotFoundException extends DomainNotFoundException {

  private final String geneIdentifier;

  public GeneNotFoundException(String geneIdentifier) {
    super("Gene not found: " + geneIdentifier);
    this.geneIdentifier = geneIdentifier;
  }

  public String geneIdentifier() {
    return geneIdentifier;
  }
}
