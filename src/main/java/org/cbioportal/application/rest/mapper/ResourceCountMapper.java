package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.ResourceCountDTO;
import org.cbioportal.domain.study.ResourceCount;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface ResourceCountMapper {
  ResourceCountMapper INSTANCE = Mappers.getMapper(ResourceCountMapper.class);

  @Mapping(target = "studyId", source = "cancerStudyIdentifier")
  ResourceCountDTO toDto(ResourceCount resourceCount);

  List<ResourceCountDTO> toDtosFromDomain(List<ResourceCount> resourceCounts);
}
