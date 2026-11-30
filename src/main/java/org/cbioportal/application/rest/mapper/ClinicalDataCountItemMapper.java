package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.ClinicalDataCountItemDTO;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper(uses = ClinicalDataCountMapper.class)
public interface ClinicalDataCountItemMapper {
  ClinicalDataCountItemMapper INSTANCE = Mappers.getMapper(ClinicalDataCountItemMapper.class);

  ClinicalDataCountItemDTO toDTO(ClinicalDataCountItem clinicalDataCountItem);

  List<ClinicalDataCountItemDTO> toDTOs(List<ClinicalDataCountItem> clinicalDataCountItems);
}
