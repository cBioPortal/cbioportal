package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.GenePanelToGeneDTO;
import org.cbioportal.domain.gene.GenePanelMapping;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface GenePanelToGeneMapper {
  GenePanelToGeneMapper INSTANCE = Mappers.getMapper(GenePanelToGeneMapper.class);

  GenePanelToGeneDTO toDto(GenePanelMapping genePanelMapping);

  List<GenePanelToGeneDTO> toDtos(List<GenePanelMapping> genePanelMappings);
}
