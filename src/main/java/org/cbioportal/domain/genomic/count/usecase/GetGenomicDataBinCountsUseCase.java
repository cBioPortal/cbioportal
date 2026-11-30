package org.cbioportal.domain.genomic.count.usecase;

import java.util.List;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.genomic.count.repository.GenomicDataRepository;
import org.cbioportal.domain.studyview.GenomicDataBinFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetGenomicDataBinCountsUseCase {

  private final GenomicDataRepository genomicDataRepository;

  public GetGenomicDataBinCountsUseCase(GenomicDataRepository genomicDataRepository) {
    this.genomicDataRepository = genomicDataRepository;
  }

  public List<ClinicalDataCount> execute(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataBinFilter> genomicDataFilters) {
    return genomicDataRepository.getGenomicDataBinCounts(
        studyViewFilterContext, genomicDataFilters);
  }
}
