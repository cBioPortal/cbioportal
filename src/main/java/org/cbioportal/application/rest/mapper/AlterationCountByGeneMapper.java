package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.cbioportal.application.rest.response.AlterationCountByGeneDTO;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = BigDecimal.class)
public interface AlterationCountByGeneMapper {
  AlterationCountByGeneMapper INSTANCE = Mappers.getMapper(AlterationCountByGeneMapper.class);

  @Mapping(
      target = "qValue",
      expression =
          "java(alterationCountByGene.qValue() == null ? null : BigDecimal.valueOf(alterationCountByGene.qValue()))")
  AlterationCountByGeneDTO toDTO(AlterationCountByGene alterationCountByGene);

  List<AlterationCountByGeneDTO> toDTOs(List<AlterationCountByGene> alterationCountByGene);
}
