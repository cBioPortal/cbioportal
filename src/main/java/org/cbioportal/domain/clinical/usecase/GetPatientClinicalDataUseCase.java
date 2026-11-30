package org.cbioportal.domain.clinical.usecase;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetPatientClinicalDataUseCase {

  private final ClinicalDataRepository clinicalDataRepository;

  public GetPatientClinicalDataUseCase(ClinicalDataRepository clinicalDataRepository) {
    this.clinicalDataRepository = clinicalDataRepository;
  }

  public List<ClinicalData> execute(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    return clinicalDataRepository.getPatientClinicalData(
        studyViewFilterContext, filteredAttributes);
  }

  public Stream<ClinicalData> stream(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    return clinicalDataRepository.streamPatientClinicalData(
        studyViewFilterContext, filteredAttributes);
  }
}
