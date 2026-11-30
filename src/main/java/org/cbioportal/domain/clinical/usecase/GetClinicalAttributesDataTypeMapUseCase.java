package org.cbioportal.domain.clinical.usecase;

import java.util.Map;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalAttributeRepository;
import org.springframework.stereotype.Service;

@Service
public class GetClinicalAttributesDataTypeMapUseCase {

  private final ClinicalAttributeRepository clinicalAttributeRepository;

  public GetClinicalAttributesDataTypeMapUseCase(
      ClinicalAttributeRepository clinicalAttributeRepository) {
    this.clinicalAttributeRepository = clinicalAttributeRepository;
  }

  public Map<String, ClinicalDataType> execute() {
    return clinicalAttributeRepository.getClinicalAttributeDatatypeMap();
  }
}
