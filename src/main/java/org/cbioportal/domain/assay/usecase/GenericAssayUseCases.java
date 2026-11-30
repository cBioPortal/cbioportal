package org.cbioportal.domain.assay.usecase;

import org.springframework.stereotype.Service;

@Service
public record GenericAssayUseCases(
    GetFilteredMolecularProfilesByAlterationType getFilteredMolecularProfilesByAlterationType,
    GetGenericAssayDataBinCounts getGenericAssayDataBinCounts,
    GetGenericAssayDataCountsUseCase getGenericAssayDataCountsUseCase,
    GetGenericAssayDataCountsByProfileTypeUseCase getGenericAssayDataCountsByProfileTypeUseCase,
    GetGenericAssayProfilesUseCase getGenericAssayProfilesUseCase,
    GetGenericAssayMetaUseCase getGenericAssayMetaUseCase) {}
