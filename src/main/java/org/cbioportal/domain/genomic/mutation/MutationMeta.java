package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;

public record MutationMeta(long totalCount, long sampleCount) implements Serializable {}
