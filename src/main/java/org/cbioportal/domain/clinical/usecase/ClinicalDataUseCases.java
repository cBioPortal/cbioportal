package org.cbioportal.domain.clinical.usecase;

import org.springframework.stereotype.Service;

@Service
public record ClinicalDataUseCases(
    GetClinicalDataCountsUseCase getClinicalDataCountsUseCase,
    GetClinicalDataForXyPlotUseCase getClinicalDataForXyPlotUseCase,
    GetPatientClinicalDataUseCase getPatientClinicalDataUseCase,
    GetSampleClinicalDataUseCase getSampleClinicalDataUseCase,
    FetchClinicalDataUseCase fetchClinicalDataUseCase,
    FetchClinicalDataMetaUseCase fetchClinicalDataMetaUseCase) {}
