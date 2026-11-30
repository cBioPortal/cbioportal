package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.DiscreteCopyNumberDataDTO;
import org.cbioportal.domain.genomic.cna.DiscreteCnaValue;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = JsonAnnotationMapperUtil.class, uses = GeneMapper.class)
public interface DiscreteCopyNumberDataMapper {
  DiscreteCopyNumberDataMapper INSTANCE = Mappers.getMapper(DiscreteCopyNumberDataMapper.class);

  @Mapping(
      target = "namespaceColumns",
      expression = "java(JsonAnnotationMapperUtil.parseNestedNamespaceMap(data.annotationJson()))")
  DiscreteCopyNumberDataDTO toDto(DiscreteCnaValue data);

  List<DiscreteCopyNumberDataDTO> toDtos(List<DiscreteCnaValue> dataList);
}
