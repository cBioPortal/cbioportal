package org.cbioportal.domain.genomic.count.usecase;

import java.util.Map;
import org.cbioportal.domain.genomic.count.repository.GenomicDataRepository;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetMutationCountsUseCase {

  private final GenomicDataRepository repository;

  public GetMutationCountsUseCase(GenomicDataRepository repository) {
    this.repository = repository;
  }

  public Map<String, Integer> execute(
      StudyViewFilterContext studyViewFilterContext, GenomicDataFilter genomicDataFilter) {
    return repository.getMutationCounts(studyViewFilterContext, genomicDataFilter);
  }
}
