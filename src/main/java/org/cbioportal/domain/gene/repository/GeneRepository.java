package org.cbioportal.domain.gene.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.GeneAlias;

public interface GeneRepository {

  List<Gene> getGenes(
      String keyword,
      String alias,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaGenes(String keyword, String alias);

  Optional<Gene> getGeneByEntrezGeneId(int entrezGeneId);

  List<Gene> getGenesByHugoGeneSymbol(String hugoGeneSymbol);

  List<Gene> getGenesByEntrezGeneIds(
      Collection<Integer> entrezGeneIds, ProjectionType projection);

  CountMeta getMetaGenesByEntrezGeneIds(Collection<Integer> entrezGeneIds);

  List<Gene> getGenesByHugoGeneSymbols(
      Collection<String> hugoGeneSymbols, ProjectionType projection);

  CountMeta getMetaGenesByHugoGeneSymbols(Collection<String> hugoGeneSymbols);

  List<String> getAliasesOfGeneByEntrezGeneId(int entrezGeneId);

  List<String> getAliasesOfGeneByHugoGeneSymbol(String hugoGeneSymbol);

  List<GeneAlias> getAllAliases();
}