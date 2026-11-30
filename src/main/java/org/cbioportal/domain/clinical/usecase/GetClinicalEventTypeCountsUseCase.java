package org.cbioportal.domain.clinical.usecase;

import java.util.List;
import org.cbioportal.domain.clinical.ClinicalEventTypeCount;
import org.cbioportal.domain.clinical.repository.ClinicalEventRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetClinicalEventTypeCountsUseCase {

  private final ClinicalEventRepository clinicalEventRepository;

  public GetClinicalEventTypeCountsUseCase(ClinicalEventRepository clinicalEventRepository) {
    this.clinicalEventRepository = clinicalEventRepository;
  }

  public List<ClinicalEventTypeCount> execute(StudyViewFilterContext studyViewFilterContext) {
    return clinicalEventRepository.getClinicalEventTypeCounts(studyViewFilterContext);
  }
}
