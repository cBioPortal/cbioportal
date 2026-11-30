package org.cbioportal.domain.gene.usecase;

import java.util.Collection;
import java.util.List;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.exception.GeneNotFoundException;
import org.cbioportal.domain.common.exception.GeneWithMultipleEntrezIdsException;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.repository.GeneRepository;
import org.springframework.stereotype.Service;

@Service
public class GeneUseCases {

  private final GeneRepository geneRepository;

  public GeneUseCases(GeneRepository geneRepository) {
    this.geneRepository = geneRepository;
  }

  public Gene getGeneByIdentifier(String geneId) {
    try {
      int entrezId = Integer.parseInt(geneId);
      return geneRepository
          .getGeneByEntrezGeneId(entrezId)
          .orElseThrow(() -> new GeneNotFoundException(geneId));
    } catch (NumberFormatException ignored) {
      List<Gene> matches = geneRepository.getGenesByHugoGeneSymbol(geneId);
      if (matches.isEmpty()) {
        throw new GeneNotFoundException(geneId);
      }
      if (matches.size() > 1) {
        throw new GeneWithMultipleEntrezIdsException(
            geneId, matches.stream().map(Gene::entrezGeneId).toList());
      }
      return matches.getFirst();
    }
  }

  public List<Gene> getGenes(
      String keyword,
      String alias,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return geneRepository.getGenes(
        keyword, alias, projection, pageSize, pageNumber, sortBy, direction);
  }

  public CountMeta getMetaGenes(String keyword, String alias) {
    return geneRepository.getMetaGenes(keyword, alias);
  }

  public List<Gene> fetchGenesByEntrezIds(
      Collection<Integer> entrezGeneIds, ProjectionType projection) {
    return geneRepository.getGenesByEntrezGeneIds(entrezGeneIds, projection);
  }

  public List<Gene> fetchGenesByHugoSymbols(
      Collection<String> hugoSymbols, ProjectionType projection) {
    return geneRepository.getGenesByHugoGeneSymbols(hugoSymbols, projection);
  }

  public List<String> getAliasesOfGene(String geneId) {
    Gene gene = getGeneByIdentifier(geneId);
    return geneRepository.getAliasesOfGeneByEntrezGeneId(gene.entrezGeneId());
  }
}
