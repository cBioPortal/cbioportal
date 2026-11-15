package org.cbioportal.domain.genomic.cna;

import java.io.Serializable;
import java.util.Set;

public record CopyNumberCountByGene(
    String hugoGeneSymbol,
    int entrezGeneId,
    int alteration,
    String cytoband,
    int numberOfAlteredCases,
    int numberOfAlteredCasesOnPanel,
    int totalCount,
    int numberOfProfiledCases,
    Double qValue,
    Set<String> matchingGenePanelIds)
    implements Serializable {

  public static CopyNumberCountByGene raw(
      String hugoGeneSymbol,
      int entrezGeneId,
      int alteration,
      String cytoband,
      int numberOfAlteredCases,
      int numberOfAlteredCasesOnPanel,
      int totalCount) {
    return new CopyNumberCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        alteration,
        cytoband,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        0,
        null,
        Set.of());
  }

  public CopyNumberCountByGene mergeCountsWith(CopyNumberCountByGene other) {
    return new CopyNumberCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        alteration,
        cytoband,
        numberOfAlteredCases + other.numberOfAlteredCases,
        numberOfAlteredCasesOnPanel + other.numberOfAlteredCasesOnPanel,
        totalCount + other.totalCount,
        numberOfProfiledCases,
        qValue,
        matchingGenePanelIds);
  }

  public CopyNumberCountByGene withProfiledData(
      int profiledCases, Set<String> panelIds) {
    return new CopyNumberCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        alteration,
        cytoband,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        profiledCases,
        qValue,
        panelIds == null ? Set.of() : Set.copyOf(panelIds));
  }

  public CopyNumberCountByGene withQValue(Double updatedQValue) {
    return new CopyNumberCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        alteration,
        cytoband,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        numberOfProfiledCases,
        updatedQValue,
        matchingGenePanelIds);
  }
}