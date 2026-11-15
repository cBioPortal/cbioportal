package org.cbioportal.domain.genomic.alteration;

import java.io.Serializable;
import java.util.Set;

public record AlterationCountByGene(
    String hugoGeneSymbol,
    int entrezGeneId,
    int numberOfAlteredCases,
    int numberOfAlteredCasesOnPanel,
    int totalCount,
    int numberOfProfiledCases,
    Double qValue,
    Set<String> matchingGenePanelIds)
    implements Serializable {

  public static AlterationCountByGene raw(
      String hugoGeneSymbol,
      int entrezGeneId,
      int numberOfAlteredCases,
      int numberOfAlteredCasesOnPanel,
      int totalCount) {
    return new AlterationCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        0,
        null,
        Set.of());
  }

  public static AlterationCountByGene ofProfiledCases(
      String hugoGeneSymbol, int entrezGeneId, int numberOfProfiledCases) {
    return new AlterationCountByGene(
        hugoGeneSymbol, entrezGeneId, 0, 0, 0, numberOfProfiledCases, null, Set.of());
  }

  public AlterationCountByGene mergeCountsWith(AlterationCountByGene other) {
    return new AlterationCountByGene(
        hugoGeneSymbol,
        entrezGeneId != 0 ? entrezGeneId : other.entrezGeneId,
        numberOfAlteredCases + other.numberOfAlteredCases,
        numberOfAlteredCasesOnPanel + other.numberOfAlteredCasesOnPanel,
        totalCount + other.totalCount,
        numberOfProfiledCases + other.numberOfProfiledCases,
        qValue != null ? qValue : other.qValue,
        matchingGenePanelIds);
  }

  public AlterationCountByGene withProfiledData(
      int updatedProfiledCases, Set<String> panelIds) {
    return new AlterationCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        updatedProfiledCases,
        qValue,
        panelIds == null ? Set.of() : Set.copyOf(panelIds));
  }

  public AlterationCountByGene withAlteredCases(int updatedAlteredCases, int updatedEntrezId) {
    return new AlterationCountByGene(
        hugoGeneSymbol,
        updatedEntrezId != 0 ? updatedEntrezId : entrezGeneId,
        updatedAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        numberOfProfiledCases,
        qValue,
        matchingGenePanelIds);
  }

  public AlterationCountByGene withQValue(Double updatedQValue) {
    return new AlterationCountByGene(
        hugoGeneSymbol,
        entrezGeneId,
        numberOfAlteredCases,
        numberOfAlteredCasesOnPanel,
        totalCount,
        numberOfProfiledCases,
        updatedQValue,
        matchingGenePanelIds);
  }
}