package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.legacy.web.parameter.GenericAssaySelectionFilter;

/**
 * Pure domain record replacing org.cbioportal.legacy.web.parameter.StudyViewFilter.
 */
public record StudyViewFilter(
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
    List<NamespaceDataFilter> namespaceDataFilters)
    implements Serializable {

  public static StudyViewFilter forStudies(List<String> studyIds) {
    return new StudyViewFilter(
        null, studyIds, null, null, null, null, null, null, null, null, null, null, null, null,
        null, null, null, null, null, null, null);
  }

  public static StudyViewFilter forSamples(List<SampleIdentifier> sampleIdentifiers) {
    return new StudyViewFilter(
        sampleIdentifiers,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  public Set<String> uniqueStudyIds() {
    Set<String> unique = new LinkedHashSet<>();
    if (sampleIdentifiers != null) {
      for (SampleIdentifier id : sampleIdentifiers) {
        if (id != null && id.studyId() != null) {
          unique.add(id.studyId());
        }
      }
    }
    if (studyIds != null) {
      for (String studyId : studyIds) {
        if (studyId != null) {
          unique.add(studyId);
        }
      }
    }
    if (customDataFilters != null) {
      for (ClinicalDataFilter filter : customDataFilters) {
        if (filter != null && filter.samples() != null) {
          for (CustomSampleIdentifier customSample : filter.samples()) {
            if (customSample != null && customSample.studyId() != null) {
              unique.add(customSample.studyId());
            }
          }
        }
      }
    }
    return Set.copyOf(unique);
  }

  public boolean isUnfilteredStudyQuery() {
    return studyIds != null
        && !studyIds.isEmpty()
        && isNullOrEmpty(sampleIdentifiers)
        && isNullOrEmpty(clinicalDataFilters)
        && isNullOrEmpty(geneFilters)
        && isNullOrEmpty(structuralVariantFilters)
        && (sampleTreatmentFilters == null || !sampleTreatmentFilters.hasFilters())
        && (sampleTreatmentGroupFilters == null || !sampleTreatmentGroupFilters.hasFilters())
        && (sampleTreatmentTargetFilters == null || !sampleTreatmentTargetFilters.hasFilters())
        && (patientTreatmentFilters == null || !patientTreatmentFilters.hasFilters())
        && (patientTreatmentGroupFilters == null || !patientTreatmentGroupFilters.hasFilters())
        && (patientTreatmentTargetFilters == null || !patientTreatmentTargetFilters.hasFilters())
        && isNullOrEmpty(genomicProfiles)
        && isNullOrEmpty(genomicDataFilters)
        && isNullOrEmpty(genericAssayDataFilters)
        && isNullOrEmpty(genericAssaySelectionFilters)
        && isNullOrEmpty(caseLists)
        && isNullOrEmpty(customDataFilters)
        && isNullOrEmpty(clinicalEventFilters)
        && isNullOrEmpty(mutationDataFilters)
        && isNullOrEmpty(namespaceDataFilters);
  }

  private static boolean isNullOrEmpty(List<?> list) {
    return list == null || list.isEmpty();
  }
}