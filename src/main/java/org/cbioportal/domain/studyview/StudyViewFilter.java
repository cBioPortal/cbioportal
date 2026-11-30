package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.cbioportal.domain.cohort.SampleIdentifier;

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

  public StudyViewFilter withoutClinicalDataFilter(String attributeId) {
    if (clinicalDataFilters == null || clinicalDataFilters.isEmpty() || attributeId == null) {
      return this;
    }
    List<ClinicalDataFilter> remaining =
        clinicalDataFilters.stream()
            .filter(f -> f != null && !attributeId.equals(f.attributeId()))
            .toList();
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        remaining,
        geneFilters,
        structuralVariantFilters,
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        genomicDataFilters,
        genericAssayDataFilters,
        genericAssaySelectionFilters,
        caseLists,
        customDataFilters,
        alterationFilter,
        clinicalEventFilters,
        mutationDataFilters,
        namespaceDataFilters);
  }

  public StudyViewFilter withoutCustomDataFilter(String attributeId) {
    if (customDataFilters == null || customDataFilters.isEmpty() || attributeId == null) {
      return this;
    }
    List<ClinicalDataFilter> remaining =
        customDataFilters.stream()
            .filter(f -> f != null && !attributeId.equals(f.attributeId()))
            .toList();
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        clinicalDataFilters,
        geneFilters,
        structuralVariantFilters,
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        genomicDataFilters,
        genericAssayDataFilters,
        genericAssaySelectionFilters,
        caseLists,
        remaining,
        alterationFilter,
        clinicalEventFilters,
        mutationDataFilters,
        namespaceDataFilters);
  }

  public StudyViewFilter withoutGenomicDataFilter(String hugoGeneSymbol, String profileType) {
    if (genomicDataFilters == null || genomicDataFilters.isEmpty()) {
      return this;
    }
    List<GenomicDataFilter> remaining =
        genomicDataFilters.stream()
            .filter(
                f ->
                    f != null
                        && !(Objects.equals(hugoGeneSymbol, f.hugoGeneSymbol())
                            && Objects.equals(profileType, f.profileType())))
            .toList();
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        clinicalDataFilters,
        geneFilters,
        structuralVariantFilters,
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        remaining,
        genericAssayDataFilters,
        genericAssaySelectionFilters,
        caseLists,
        customDataFilters,
        alterationFilter,
        clinicalEventFilters,
        mutationDataFilters,
        namespaceDataFilters);
  }

  public StudyViewFilter withoutGenericAssayDataFilter(String stableId) {
    if (genericAssayDataFilters == null || genericAssayDataFilters.isEmpty() || stableId == null) {
      return this;
    }
    List<GenericAssayDataFilter> remaining =
        genericAssayDataFilters.stream()
            .filter(f -> f != null && !stableId.equals(f.stableId()))
            .toList();
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        clinicalDataFilters,
        geneFilters,
        structuralVariantFilters,
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        genomicDataFilters,
        remaining,
        genericAssaySelectionFilters,
        caseLists,
        customDataFilters,
        alterationFilter,
        clinicalEventFilters,
        mutationDataFilters,
        namespaceDataFilters);
  }

  public StudyViewFilter withoutMutationDataFilter(
      String hugoGeneSymbol, String profileType, MutationFilterCategorization categorization) {
    if (mutationDataFilters == null || mutationDataFilters.isEmpty()) {
      return this;
    }
    List<MutationDataFilter> remaining =
        mutationDataFilters.stream()
            .filter(
                f ->
                    f != null
                        && !(Objects.equals(hugoGeneSymbol, f.hugoGeneSymbol())
                            && Objects.equals(profileType, f.profileType())
                            && f.categorization() == categorization))
            .toList();
    return new StudyViewFilter(
        sampleIdentifiers,
        studyIds,
        clinicalDataFilters,
        geneFilters,
        structuralVariantFilters,
        sampleTreatmentFilters,
        sampleTreatmentGroupFilters,
        sampleTreatmentTargetFilters,
        patientTreatmentFilters,
        patientTreatmentGroupFilters,
        patientTreatmentTargetFilters,
        genomicProfiles,
        genomicDataFilters,
        genericAssayDataFilters,
        genericAssaySelectionFilters,
        caseLists,
        customDataFilters,
        alterationFilter,
        clinicalEventFilters,
        remaining,
        namespaceDataFilters);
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
