package org.cbioportal.application.rest.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.cbioportal.application.rest.response.CoExpressionDTO;
import org.cbioportal.domain.genomic.coexpression.CoExpression;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = BigDecimal.class)
public interface CoExpressionMapper {
  CoExpressionMapper INSTANCE = Mappers.getMapper(CoExpressionMapper.class);

  @Mapping(
      target = "spearmansCorrelation",
      expression =
          "java(coExpression.spearmansCorrelation() == null ? null : BigDecimal.valueOf(coExpression.spearmansCorrelation()))")
  @Mapping(
      target = "pValue",
      expression =
          "java(coExpression.pValue() == null ? null : BigDecimal.valueOf(coExpression.pValue()))")
  CoExpressionDTO toDTO(CoExpression coExpression);

  List<CoExpressionDTO> toDTOs(List<CoExpression> coExpressions);
}
