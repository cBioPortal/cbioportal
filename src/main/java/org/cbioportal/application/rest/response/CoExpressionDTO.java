package org.cbioportal.application.rest.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(name = "CoExpression", description = "Represents a co-expression result")
public record CoExpressionDTO(
    String geneticEntityId,
    String geneticEntityType,
    BigDecimal spearmansCorrelation,
    BigDecimal pValue) {}
