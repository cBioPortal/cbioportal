package org.cbioportal.domain.studyview;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.profile.MolecularProfile;

/**
 * Pure domain factory building StudyViewFilterContext without DataSource enums or legacy utilities.
 */
public final class StudyViewFilterFactory {

  private StudyViewFilterFactory() {}

  public static StudyViewFilterContext make(
      StudyViewFilter base, List<MolecularProfile> genericAssayProfiles) {
    List<CustomSampleIdentifier> customSamples = extractCustomDataSamples(base);
    List<String> involvedStudies = extractInvolvedCancerStudies(base);

    List<ClinicalDataFilter> mergedClinical = mergeClinicalFilters(base.clinicalDataFilters());
    List<GenomicDataFilter> mergedGenomic = mergeGenomicFilters(base.genomicDataFilters());
    List<GenericAssayDataFilter> mergedAssay =
        mergeGenericAssayFilters(base.genericAssayDataFilters());

    CategorizedGenericAssayDataCountFilter categorizedAssay =
        CategorizedGenericAssayDataCountFilter.fromProfiles(genericAssayProfiles, mergedAssay);

    return new StudyViewFilterContext(
        base.sampleIdentifiers(),
        base.studyIds(),
        mergedClinical,
        base.geneFilters(),
        base.structuralVariantFilters(),
        base.sampleTreatmentFilters(),
        base.sampleTreatmentGroupFilters(),
        base.sampleTreatmentTargetFilters(),
        base.patientTreatmentFilters(),
        base.patientTreatmentGroupFilters(),
        base.patientTreatmentTargetFilters(),
        base.genomicProfiles(),
        mergedGenomic,
        mergedAssay,
        base.genericAssaySelectionFilters(),
        base.caseLists(),
        base.customDataFilters(),
        base.alterationFilter(),
        base.clinicalEventFilters(),
        base.mutationDataFilters(),
        customSamples,
        involvedStudies,
        categorizedAssay);
  }

  public static List<CustomSampleIdentifier> extractCustomDataSamples(StudyViewFilter filter) {
    if (filter.customDataFilters() == null || filter.customDataFilters().isEmpty()) {
      return List.of();
    }
    List<CustomSampleIdentifier> samples = new ArrayList<>();
    for (ClinicalDataFilter customFilter : filter.customDataFilters()) {
      if (customFilter != null && customFilter.samples() != null) {
        samples.addAll(customFilter.samples());
      }
    }
    return List.copyOf(samples);
  }

  public static List<String> extractInvolvedCancerStudies(StudyViewFilter filter) {
    Set<String> studies = new LinkedHashSet<>();
    if (filter.studyIds() != null) {
      studies.addAll(filter.studyIds());
    }
    if (filter.sampleIdentifiers() != null) {
      for (SampleIdentifier id : filter.sampleIdentifiers()) {
        if (id != null && id.studyId() != null) {
          studies.add(id.studyId());
        }
      }
    }
    if (filter.customDataFilters() != null) {
      for (ClinicalDataFilter cdf : filter.customDataFilters()) {
        if (cdf != null && cdf.samples() != null) {
          for (CustomSampleIdentifier csi : cdf.samples()) {
            if (csi != null && csi.studyId() != null) {
              studies.add(csi.studyId());
            }
          }
        }
      }
    }
    return List.copyOf(studies);
  }

  private static List<ClinicalDataFilter> mergeClinicalFilters(List<ClinicalDataFilter> filters) {
    if (filters == null || filters.isEmpty()) {
      return List.of();
    }
    Map<String, List<DataFilterValue>> byAttr = new LinkedHashMap<>();
    Map<String, ClinicalDataFilter> protoByAttr = new LinkedHashMap<>();
    for (ClinicalDataFilter f : filters) {
      if (f == null || !f.hasValues() || f.attributeId() == null) {
        continue;
      }
      protoByAttr.putIfAbsent(f.attributeId(), f);
      byAttr.computeIfAbsent(f.attributeId(), k -> new ArrayList<>()).addAll(f.values());
    }
    return byAttr.entrySet().stream()
        .map(
            e -> {
              ClinicalDataFilter p = protoByAttr.get(e.getKey());
              return new ClinicalDataFilter(
                  e.getKey(),
                  List.copyOf(e.getValue()),
                  p.samples(),
                  p.datatype(),
                  p.displayName());
            })
        .toList();
  }

  private static List<GenomicDataFilter> mergeGenomicFilters(List<GenomicDataFilter> filters) {
    if (filters == null || filters.isEmpty()) {
      return List.of();
    }
    record Key(String hugoGeneSymbol, String profileType) {}
    Map<Key, List<DataFilterValue>> byKey = new LinkedHashMap<>();
    for (GenomicDataFilter f : filters) {
      if (f == null || !f.hasValues()) {
        continue;
      }
      byKey
          .computeIfAbsent(new Key(f.hugoGeneSymbol(), f.profileType()), k -> new ArrayList<>())
          .addAll(f.values());
    }
    return byKey.entrySet().stream()
        .map(
            e ->
                new GenomicDataFilter(
                    e.getKey().hugoGeneSymbol(),
                    e.getKey().profileType(),
                    List.copyOf(e.getValue())))
        .toList();
  }

  private static List<GenericAssayDataFilter> mergeGenericAssayFilters(
      List<GenericAssayDataFilter> filters) {
    if (filters == null || filters.isEmpty()) {
      return List.of();
    }
    record Key(String stableId, String profileType) {}
    Map<Key, List<DataFilterValue>> byKey = new LinkedHashMap<>();
    for (GenericAssayDataFilter f : filters) {
      if (f == null || !f.hasValues()) {
        continue;
      }
      byKey
          .computeIfAbsent(new Key(f.stableId(), f.profileType()), k -> new ArrayList<>())
          .addAll(f.values());
    }
    return byKey.entrySet().stream()
        .map(
            e ->
                new GenericAssayDataFilter(
                    e.getKey().stableId(), e.getKey().profileType(), List.copyOf(e.getValue())))
        .toList();
  }
}