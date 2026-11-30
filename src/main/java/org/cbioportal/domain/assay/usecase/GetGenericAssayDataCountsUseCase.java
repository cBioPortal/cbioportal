package org.cbioportal.domain.assay.usecase;

import java.util.List;
import org.cbioportal.domain.assay.GenericAssayDataCountItem;
import org.cbioportal.domain.assay.repository.GenericAssayRepository;
import org.cbioportal.domain.studyview.GenericAssayDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetGenericAssayDataCountsUseCase {

  private final GenericAssayRepository genericAssayRepository;

  public GetGenericAssayDataCountsUseCase(GenericAssayRepository genericAssayRepository) {
    this.genericAssayRepository = genericAssayRepository;
  }

  public List<GenericAssayDataCountItem> execute(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataFilter> genericAssayDataFilters) {
    return genericAssayRepository.getGenericAssayDataCounts(
        studyViewFilterContext, genericAssayDataFilters);
  }
}
