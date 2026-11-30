package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.cbioportal.application.rest.response.AlterationEnrichmentDTO;
import org.cbioportal.domain.genomic.alteration.AlterationEnrichment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = BigDecimal.class)
public interface AlterationEnrichmentMapper {
  AlterationEnrichmentMapper INSTANCE = Mappers.getMapper(AlterationEnrichmentMapper.class);

  @Mapping(target = "cytoband", ignore = true)
  @Mapping(
      target = "pValue",
      expression = "java(BigDecimal.valueOf(alterationEnrichment.pValue()))")
  AlterationEnrichmentDTO toDTO(AlterationEnrichment alterationEnrichment);

  List<AlterationEnrichmentDTO> toDTOs(List<AlterationEnrichment> alterationEnrichment);

  Collection<AlterationEnrichmentDTO> toDTOs(Collection<AlterationEnrichment> alterationEnrichment);
}
