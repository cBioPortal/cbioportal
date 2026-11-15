package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.math.BigDecimal;

public record BinsGeneratorConfig(
    BigDecimal binSize,
    BigDecimal minBinCutoff,
    BigDecimal maxBinCutoff)
    implements Serializable {}