package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.legacy.web.parameter.GenericAssaySelectionFilter;

/**
 * Pure domain filter context with zero legacy or DataSource imports (Invariants 8 & 11).
 */
public record StudyViewFilterContext(
    List<SampleIdentifier> sampleIdentifiers,
    List<String> studyIds,
    List<ClinicalDataFilter> clinicalDataFilters,
    List<GeneFilter> geneFilters,
    List<StudyViewStructuralVariantFilter> structuralVariantFilters,
    AndedSampleTreatmentFilters sampleTreatmentFilters,
    AndedSampleTreatmentFilters sampleTreatmentGroupFilters,
    AndedSampleTreatmentFilters sampleTreatmentTargetFilters,
    AndedPatientTreatmentFilters patientTreatmentFilters,
    AndedPatientTreatmentFilters patientTreatmentGroupFilters,
    AndedPatientTreatmentFilters patientTreatmentTargetFilters,
    List<List<String>> genomicProfiles,
    List<GenomicDataFilter> genomicDataFilters,
    List<GenericAssayDataFilter> genericAssayDataFilters,
    List<GenericAssaySelectionFilter> genericAssaySelectionFilters,
    List<List<String>> caseLists,
    List<ClinicalDataFilter> customDataFilters,
    AlterationFilter alterationFilter,
    List<DataFilter> clinicalEventFilters,
    List<MutationDataFilter> mutationDataFilters,
    List<CustomSampleIdentifier> customSampleIdentifiers,
    List<String> customDataFilterCancerStudies,
    CategorizedGenericAssayDataCountFilter categorizedGenericAssayDataCountFilter)
    implements Serializable {

  public List<String> filteredSampleCompositeKeys() {
    if (sampleIdentifiers == null || sampleIdentifiers.isEmpty()) {
      return List.of();
    }
    return sampleIdentifiers.stream()
        .map(SampleIdentifier::toCompositeClickHouseKey)
        .distinct()
        .toList();
  }

  public List<String> effectiveStudyIds() {
    if (customDataFilterCancerStudies != null && !customDataFilterCancerStudies.isEmpty()) {
      return customDataFilterCancerStudies;
    }
    return studyIds != null ? studyIds : List.of();
  }

  public boolean isCategoricalClinicalDataFilter(ClinicalDataFilter clinicalDataFilter) {
    if (clinicalDataFilter == null
        || clinicalDataFilter.values() == null
        || clinicalDataFilter.values().isEmpty()) {
      return false;
    }
    DataFilterValue firstValue = clinicalDataFilter.values().getFirst();
    DataFilterValue lastValue = clinicalDataFilter.values().getLast();
    DataFilterValue probe =
        firstValue.start() == null && firstValue.end() == null && firstValue.value() == null
            ? lastValue
            : firstValue;
    return probe.value() != null;
  }
}