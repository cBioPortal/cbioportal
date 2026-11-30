package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.cbioportal.application.rest.response.CopyNumberSegDTO;
import org.cbioportal.domain.genomic.cna.CopyNumberSegment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = BigDecimal.class)
public interface CopyNumberSegMapper {
  CopyNumberSegMapper INSTANCE = Mappers.getMapper(CopyNumberSegMapper.class);

  @Mapping(target = "chromosome", source = "chr")
  @Mapping(target = "numberOfProbes", source = "numProbes")
  @Mapping(target = "start", expression = "java((int) copyNumberSegment.start())")
  @Mapping(target = "end", expression = "java((int) copyNumberSegment.end())")
  @Mapping(
      target = "segmentMean",
      expression = "java(BigDecimal.valueOf(copyNumberSegment.segmentMean()))")
  CopyNumberSegDTO toDto(CopyNumberSegment copyNumberSegment);

  List<CopyNumberSegDTO> toDtos(List<CopyNumberSegment> copyNumberSegments);
}
