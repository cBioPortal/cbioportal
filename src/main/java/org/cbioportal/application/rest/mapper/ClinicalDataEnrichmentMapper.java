package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.cbioportal.application.rest.response.ClinicalDataEnrichmentDTO;
import org.cbioportal.domain.clinical.ClinicalDataEnrichment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(
    uses = {ClinicalAttributeMapper.class},
    imports = {BigDecimal.class})
public interface ClinicalDataEnrichmentMapper {
  ClinicalDataEnrichmentMapper INSTANCE = Mappers.getMapper(ClinicalDataEnrichmentMapper.class);

  @Mapping(target = "method", expression = "java(clinicalDataEnrichment.method().displayName())")
  @Mapping(
      target = "score",
      expression = "java(BigDecimal.valueOf(clinicalDataEnrichment.score()))")
  @Mapping(
      target = "pValue",
      expression = "java(BigDecimal.valueOf(clinicalDataEnrichment.pValue()))")
  ClinicalDataEnrichmentDTO toClinicalDataEnrichmentDTO(
      ClinicalDataEnrichment clinicalDataEnrichment);

  List<ClinicalDataEnrichmentDTO> toDTOs(List<ClinicalDataEnrichment> clinicalDataEnrichments);
}
