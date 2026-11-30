package org.cbioportal.domain.common.exception;

import java.util.List;

public final class GeneWithMultipleEntrezIdsException extends RuntimeException {

  private final String hugoSymbol;
  private final List<Integer> entrezGeneIds;

  public GeneWithMultipleEntrezIdsException(String hugoSymbol, List<Integer> entrezGeneIds) {
    super("Multiple Entrez Gene IDs found for Hugo symbol " + hugoSymbol + ": " + entrezGeneIds);
    this.hugoSymbol = hugoSymbol;
    this.entrezGeneIds = List.copyOf(entrezGeneIds);
  }

  public String hugoSymbol() {
    return hugoSymbol;
  }

  public List<Integer> entrezGeneIds() {
    return entrezGeneIds;
  }
}
