package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.cbioportal.application.rest.response.CopyNumberCountByGeneDTO;
import org.cbioportal.domain.genomic.cna.CopyNumberCountByGene;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = BigDecimal.class)
public interface CopyNumberCountByGeneMapper {
  CopyNumberCountByGeneMapper INSTANCE = Mappers.getMapper(CopyNumberCountByGeneMapper.class);

  @Mapping(
      target = "qValue",
      expression =
          "java(copyNumberCountByGene.qValue() == null ? null : BigDecimal.valueOf(copyNumberCountByGene.qValue()))")
  CopyNumberCountByGeneDTO toDTO(CopyNumberCountByGene copyNumberCountByGene);

  List<CopyNumberCountByGeneDTO> toDTOs(List<CopyNumberCountByGene> copyNumberCountByGene);
}
