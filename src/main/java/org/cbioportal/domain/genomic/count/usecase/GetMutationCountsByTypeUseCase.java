package org.cbioportal.domain.genomic.count.usecase;

import java.util.List;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.genomic.count.repository.GenomicDataRepository;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetMutationCountsByTypeUseCase {

  private final GenomicDataRepository repository;

  public GetMutationCountsByTypeUseCase(GenomicDataRepository repository) {
    this.repository = repository;
  }

  public List<GenomicDataCountItem> execute(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataFilter> genomicDataFilters,
      boolean includeSampleIds) {
    String hugoGeneSymbol = null;
    if (includeSampleIds) {
      if (genomicDataFilters == null || genomicDataFilters.size() != 1) {
        throw new IllegalArgumentException(
            "Only one gene allowed in GenomicDataFilter list when includeSampleIds is true");
      }
      hugoGeneSymbol = genomicDataFilters.getFirst().hugoGeneSymbol();
    }
    return repository.getMutationCountsByType(
        studyViewFilterContext, genomicDataFilters, includeSampleIds, hugoGeneSymbol);
  }
}
