package org.cbioportal.domain.genomic.count.usecase;

import org.springframework.stereotype.Service;

@Service
public record GenomicDataUseCases(
    GetCNACountsByGeneSpecificUseCase getCNACountsByGeneSpecificUseCase,
    GetGenomicDataBinCountsUseCase getGenomicDataBinCountsUseCase,
    GetMolecularProfileSampleCountsUseCase getMolecularProfileSampleCountsUseCase,
    GetMutationCountsByTypeUseCase getMutationCountsByTypeUseCase,
    GetMutationCountsUseCase getMutationCountsUseCase) {}
