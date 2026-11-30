package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.GeneDTO;
import org.cbioportal.domain.gene.Gene;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface GeneMapper {
  GeneMapper INSTANCE = Mappers.getMapper(GeneMapper.class);

  GeneDTO toGeneDTO(Gene gene);

  List<GeneDTO> toGeneDTOs(List<Gene> genes);
}
