package org.cbioportal.domain.assay.usecase;

import java.util.List;
import org.cbioportal.domain.assay.repository.GenericAssayRepository;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.studyview.GenericAssayDataBinFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetGenericAssayDataBinCounts {

  private final GenericAssayRepository genericAssayRepository;

  public GetGenericAssayDataBinCounts(GenericAssayRepository genericAssayRepository) {
    this.genericAssayRepository = genericAssayRepository;
  }

  public List<ClinicalDataCount> execute(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataBinFilter> genericAssayDataBinFilters) {
    return genericAssayRepository.getGenericAssayDataBinCounts(
        studyViewFilterContext, genericAssayDataBinFilters);
  }
}
