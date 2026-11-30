package org.cbioportal.domain.genomic.count.usecase;

import java.util.List;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.genomic.count.repository.GenomicDataRepository;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetCNACountsByGeneSpecificUseCase {

  private final GenomicDataRepository repository;

  public GetCNACountsByGeneSpecificUseCase(GenomicDataRepository repository) {
    this.repository = repository;
  }

  public List<GenomicDataCountItem> execute(
      StudyViewFilterContext studyViewFilterContext, List<GenomicDataFilter> genomicDataFilters) {
    return repository.getCNACounts(studyViewFilterContext, genomicDataFilters);
  }
}
