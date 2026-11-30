package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.TypeOfCancerDTO;
import org.cbioportal.domain.study.CancerType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface TypeOfCancerMapper {
  TypeOfCancerMapper INSTANCE = Mappers.getMapper(TypeOfCancerMapper.class);

  @Mapping(target = "cancerTypeId", source = "id")
  TypeOfCancerDTO toDto(CancerType cancerType);

  List<TypeOfCancerDTO> toDtos(List<CancerType> cancerTypes);
}
