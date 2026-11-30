package org.cbioportal.domain.genomic.mutation.usecase;

import org.springframework.stereotype.Service;

@Service
public record MutationUseCases(
    FetchMetaMutationsUseCase fetchMetaMutationsUseCase,
    FetchAllMutationsInProfileUseCase fetchAllMutationsInProfileUseCase) {}
