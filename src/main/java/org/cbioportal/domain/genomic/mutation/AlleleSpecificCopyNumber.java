package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;

public record AlleleSpecificCopyNumber(
    String ascnIntegerCopyNumber,
    String ascnMethod,
    Double ccfExpectedCopiesUpper,
    Double ccfExpectedCopies,
    String clonal,
    Integer minorCopyNumber,
    Integer expectedAltCopies,
    Integer totalCopyNumber)
    implements Serializable {}
