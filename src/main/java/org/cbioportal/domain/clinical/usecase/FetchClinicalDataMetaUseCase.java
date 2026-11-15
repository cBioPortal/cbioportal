package org.cbioportal.domain.clinical.usecase;

import org.cbioportal.domain.clinical.ClinicalDataMultiStudyFilter;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.springframework.stereotype.Service;

@Service
public class FetchClinicalDataMetaUseCase {

  private final ClinicalDataRepository clinicalDataRepository;

  public FetchClinicalDataMetaUseCase(ClinicalDataRepository clinicalDataRepository) {
    this.clinicalDataRepository = clinicalDataRepository;
  }

  public int execute(
      ClinicalDataMultiStudyFilter filter, ClinicalDataType clinicalDataType) {
    return clinicalDataRepository.fetchClinicalDataMeta(
        filter.compositeUniqueIds(),
        filter.attributeIds(),
        filter.distinctStudyIds(),
        clinicalDataType);
  }
}