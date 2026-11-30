package org.cbioportal.domain.clinical.usecase;

import java.util.List;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.repository.ClinicalAttributeRepository;
import org.springframework.stereotype.Service;

@Service
public class GetClinicalAttributesForStudiesUseCase {

  private final ClinicalAttributeRepository clinicalAttributeRepository;

  public GetClinicalAttributesForStudiesUseCase(
      ClinicalAttributeRepository clinicalAttributeRepository) {
    this.clinicalAttributeRepository = clinicalAttributeRepository;
  }

  public List<ClinicalAttribute> execute(List<String> studyIds) {
    return clinicalAttributeRepository.getClinicalAttributesForStudies(studyIds);
  }

  public List<ClinicalAttribute> executeDetailed(List<String> studyIds) {
    return clinicalAttributeRepository.getClinicalAttributesForStudiesDetailed(studyIds);
  }
}
