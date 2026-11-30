package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

public record GenomicDataBinFilter(
    String hugoGeneSymbol,
    String profileType,
    boolean disableLogScale,
    List<BigDecimal> customBins,
    DataBinMethod binMethod,
    BinsGeneratorConfig binsGeneratorConfig,
    BigDecimal start,
    BigDecimal end)
    implements Serializable {}
