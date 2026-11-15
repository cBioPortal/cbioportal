package org.cbioportal.domain.clinical.usecase;

import java.util.List;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.clinical.util.ClinicalAttributeUtil;
import org.cbioportal.domain.clinical.util.ClinicalAttributeUtil.CategorizedClinicalAttributeIds;
import org.cbioportal.domain.cohort.usecase.GetFilteredPatientCountUseCase;
import org.cbioportal.domain.cohort.usecase.GetFilteredSamplesCountUseCase;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetClinicalDataCountsUseCase {

  private final ClinicalDataRepository clinicalDataRepository;
  private final GetClinicalAttributesForStudiesUseCase getClinicalAttributesForStudiesUseCase;
  private final GetFilteredSamplesCountUseCase getFilteredSamplesCountUseCase;
  private final GetFilteredPatientCountUseCase getFilteredPatientCountUseCase;

  public GetClinicalDataCountsUseCase(
      ClinicalDataRepository clinicalDataRepository,
      GetClinicalAttributesForStudiesUseCase getClinicalAttributesForStudiesUseCase,
      GetFilteredSamplesCountUseCase getFilteredSamplesCountUseCase,
      GetFilteredPatientCountUseCase getFilteredPatientCountUseCase) {
    this.clinicalDataRepository = clinicalDataRepository;
    this.getClinicalAttributesForStudiesUseCase = getClinicalAttributesForStudiesUseCase;
    this.getFilteredSamplesCountUseCase = getFilteredSamplesCountUseCase;
    this.getFilteredPatientCountUseCase = getFilteredPatientCountUseCase;
  }

  public List<ClinicalDataCountItem> execute(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    List<String> involvedCancerStudies = studyViewFilterContext.effectiveStudyIds();

    List<ClinicalAttribute> clinicalAttributes =
        getClinicalAttributesForStudiesUseCase.execute(involvedCancerStudies);

    List<ClinicalAttribute> filteredClinicalAttributes =
        clinicalAttributes.stream()
            .filter(attr -> filteredAttributes.contains(attr.attrId()))
            .toList();

    CategorizedClinicalAttributeIds categorizedAttributeIds =
        ClinicalAttributeUtil.categorizeClinicalAttributes(filteredClinicalAttributes);

    List<ClinicalDataCountItem> rawCounts =
        clinicalDataRepository.getClinicalDataCounts(
            studyViewFilterContext,
            categorizedAttributeIds.sampleAttributeIds(),
            categorizedAttributeIds.patientAttributeIds(),
            categorizedAttributeIds.conflictingAttributeIds());

    List<ClinicalDataCountItem> normalized =
        rawCounts.stream()
            .map(item -> item.withCounts(ClinicalAttributeUtil.normalizeDataCounts(item.counts())))
            .toList();

    if (normalized.size() != filteredAttributes.size()) {
      int filteredSampleCount = getFilteredSamplesCountUseCase.execute(studyViewFilterContext);
      int filteredPatientCount = getFilteredPatientCountUseCase.execute(studyViewFilterContext);
      normalized =
          ClinicalAttributeUtil.addClinicalDataCountsForMissingAttributes(
              normalized,
              filteredClinicalAttributes,
              filteredSampleCount,
              filteredPatientCount);
    }

    return ClinicalAttributeUtil.mergeClinicalDataCounts(normalized);
  }
}