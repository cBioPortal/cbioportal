package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.SampleListDTO;
import org.cbioportal.domain.cohort.SampleList;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(uses = CancerStudyMapper.class)
public interface SampleListMapper {
  SampleListMapper INSTANCE = Mappers.getMapper(SampleListMapper.class);

  @Mapping(target = "study", source = "cancerStudy")
  @Mapping(
      target = "category",
      expression =
          "java(sampleList.category() == null ? null : sampleList.category().dbCategory())")
  @Mapping(
      target = "sampleCount",
      expression = "java(sampleList.sampleIds() == null ? null : sampleList.sampleIds().size())")
  SampleListDTO toDto(SampleList sampleList);

  List<SampleListDTO> toDtos(List<SampleList> sampleLists);
}
