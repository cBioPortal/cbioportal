package org.cbioportal.domain.studyview;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.assay.GenericAssayDataCountItem;
import org.cbioportal.domain.assay.usecase.GenericAssayUseCases;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.ClinicalEventTypeCount;
import org.cbioportal.domain.clinical.usecase.ClinicalDataUseCases;
import org.cbioportal.domain.clinical.usecase.GetClinicalAttributesDataTypeMapUseCase;
import org.cbioportal.domain.clinical.usecase.GetClinicalAttributesForStudiesUseCase;
import org.cbioportal.domain.clinical.usecase.GetClinicalEventTypeCountsUseCase;
import org.cbioportal.domain.cohort.CaseListDataCount;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.usecase.GetCaseListDataCountsUseCase;
import org.cbioportal.domain.cohort.usecase.GetFilteredSamplesUseCase;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;
import org.cbioportal.domain.genomic.alteration.usecase.AlterationCountByGeneUseCases;
import org.cbioportal.domain.genomic.cna.CopyNumberCountByGene;
import org.cbioportal.domain.genomic.count.GenomicDataCount;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.genomic.count.usecase.GenomicDataUseCases;
import org.cbioportal.domain.profile.AlterationType;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.treatment.PatientTreatmentReport;
import org.cbioportal.domain.treatment.SampleTreatmentReport;
import org.cbioportal.domain.treatment.usecase.TreatmentCountReportUseCases;
import org.springframework.stereotype.Service;

@Service
public class StudyViewService {

  private static final String ASSAY_PROFILES_CACHE_KEY = "ALL_GENERIC_ASSAY_PROFILES";

  private final GetFilteredSamplesUseCase getFilteredSamplesUseCase;
  private final AlterationCountByGeneUseCases alterationCountByGeneUseCases;
  private final GetClinicalEventTypeCountsUseCase getClinicalEventTypeCountsUseCase;
  private final TreatmentCountReportUseCases treatmentCountReportUseCases;
  private final GetClinicalAttributesForStudiesUseCase getClinicalAttributesForStudiesUseCase;
  private final GetCaseListDataCountsUseCase getCaseListDataCountsUseCase;
  private final GetClinicalAttributesDataTypeMapUseCase getClinicalAttributesDataTypeMapUseCase;
  private final ClinicalDataUseCases clinicalDataUseCases;
  private final GenomicDataUseCases genomicDataUseCases;
  private final GenericAssayUseCases genericAssayUseCases;

  private final Cache<String, List<MolecularProfile>> genericAssayProfilesCache =
      Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(60)).maximumSize(1).build();

  public StudyViewService(
      GetFilteredSamplesUseCase getFilteredSamplesUseCase,
      AlterationCountByGeneUseCases alterationCountByGeneUseCases,
      GetClinicalEventTypeCountsUseCase getClinicalEventTypeCountsUseCase,
      TreatmentCountReportUseCases treatmentCountReportUseCases,
      GetClinicalAttributesForStudiesUseCase getClinicalAttributesForStudiesUseCase,
      GetCaseListDataCountsUseCase getCaseListDataCountsUseCase,
      GetClinicalAttributesDataTypeMapUseCase getClinicalAttributesDataTypeMapUseCase,
      ClinicalDataUseCases clinicalDataUseCases,
      GenomicDataUseCases genomicDataUseCases,
      GenericAssayUseCases genericAssayUseCases) {
    this.getFilteredSamplesUseCase = getFilteredSamplesUseCase;
    this.alterationCountByGeneUseCases = alterationCountByGeneUseCases;
    this.getClinicalEventTypeCountsUseCase = getClinicalEventTypeCountsUseCase;
    this.treatmentCountReportUseCases = treatmentCountReportUseCases;
    this.getClinicalAttributesForStudiesUseCase = getClinicalAttributesForStudiesUseCase;
    this.getCaseListDataCountsUseCase = getCaseListDataCountsUseCase;
    this.getClinicalAttributesDataTypeMapUseCase = getClinicalAttributesDataTypeMapUseCase;
    this.clinicalDataUseCases = clinicalDataUseCases;
    this.genomicDataUseCases = genomicDataUseCases;
    this.genericAssayUseCases = genericAssayUseCases;
  }

  public List<Sample> getFilteredSamples(StudyViewFilter studyViewFilter) {
    return getFilteredSamplesUseCase.execute(buildStudyViewFilterContext(studyViewFilter));
  }

  public List<AlterationCountByGene> getMutatedGenes(StudyViewFilter studyViewFilter) {
    return alterationCountByGeneUseCases
        .getAlterationCountByGeneUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), AlterationType.MUTATION_EXTENDED);
  }

  public List<CopyNumberCountByGene> getCnaGenes(StudyViewFilter studyViewFilter) {
    return alterationCountByGeneUseCases
        .getCnaAlterationCountByGeneUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter));
  }

  public List<AlterationCountByGene> getStructuralVariantGenes(StudyViewFilter studyViewFilter) {
    return alterationCountByGeneUseCases
        .getAlterationCountByGeneUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), AlterationType.STRUCTURAL_VARIANT);
  }

  public List<GenomicDataCount> getMolecularProfileSampleCounts(StudyViewFilter studyViewFilter) {
    return genomicDataUseCases
        .getMolecularProfileSampleCountsUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter));
  }

  public List<ClinicalEventTypeCount> getClinicalEventTypeCounts(StudyViewFilter studyViewFilter) {
    return getClinicalEventTypeCountsUseCase.execute(buildStudyViewFilterContext(studyViewFilter));
  }

  public PatientTreatmentReport getPatientTreatmentReport(StudyViewFilter studyViewFilter) {
    return treatmentCountReportUseCases
        .getPatientTreatmentReportUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter));
  }

  public SampleTreatmentReport getSampleTreatmentReport(
      StudyViewFilter studyViewFilter, ProjectionType projection) {
    return treatmentCountReportUseCases
        .getSampleTreatmentReportUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), projection);
  }

  public List<ClinicalDataCountItem> getGenomicDataBinCounts(
      StudyViewFilter studyViewFilter, List<GenomicDataBinFilter> genomicDataBinFilters) {
    List<ClinicalDataCount> rawCounts =
        genomicDataUseCases
            .getGenomicDataBinCountsUseCase()
            .execute(buildStudyViewFilterContext(studyViewFilter), genomicDataBinFilters);
    return groupClinicalDataCounts(rawCounts);
  }

  public List<ClinicalDataCountItem> getGenericAssayDataBinCounts(
      StudyViewFilter studyViewFilter, List<GenericAssayDataBinFilter> genericAssayDataBinFilters) {
    List<ClinicalDataCount> rawCounts =
        genericAssayUseCases
            .getGenericAssayDataBinCounts()
            .execute(buildStudyViewFilterContext(studyViewFilter), genericAssayDataBinFilters);
    return groupClinicalDataCounts(rawCounts);
  }

  public Map<String, ClinicalDataType> getClinicalAttributeDataTypeMap() {
    return getClinicalAttributesDataTypeMapUseCase.execute();
  }

  public List<ClinicalDataCountItem> getClinicalDataCounts(
      StudyViewFilter studyViewFilter, List<String> filteredAttributes) {
    return clinicalDataUseCases
        .getClinicalDataCountsUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), filteredAttributes);
  }

  public List<ClinicalAttribute> getClinicalAttributesForStudies(List<String> studyIds) {
    return getClinicalAttributesForStudiesUseCase.execute(studyIds);
  }

  public List<CaseListDataCount> getCaseListDataCounts(StudyViewFilter studyViewFilter) {
    List<CaseListDataCount> rawCounts =
        getCaseListDataCountsUseCase.execute(buildStudyViewFilterContext(studyViewFilter));
    return mergeCaseListCounts(rawCounts);
  }

  public List<ClinicalData> getPatientClinicalData(
      StudyViewFilter studyViewFilter, List<String> attributeIds) {
    return clinicalDataUseCases
        .getPatientClinicalDataUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), attributeIds);
  }

  public List<ClinicalData> getSampleClinicalData(
      StudyViewFilter studyViewFilter, List<String> attributeIds) {
    return clinicalDataUseCases
        .getSampleClinicalDataUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), attributeIds);
  }

  public List<GenomicDataCountItem> getCNACountsByGeneSpecific(
      StudyViewFilter studyViewFilter, List<GenomicDataFilter> genomicDataFilters) {
    return genomicDataUseCases
        .getCNACountsByGeneSpecificUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), genomicDataFilters);
  }

  public List<GenericAssayDataCountItem> getGenericAssayDataCounts(
      StudyViewFilter studyViewFilter, List<GenericAssayDataFilter> genericAssayDataFilters) {
    return genericAssayUseCases
        .getGenericAssayDataCountsUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), genericAssayDataFilters);
  }

  public List<GenericAssayDataCountItem> getGenericAssayDataCounts(
      StudyViewFilter studyViewFilter, String profileType) {
    return genericAssayUseCases
        .getGenericAssayDataCountsByProfileTypeUseCase()
        .execute(buildStudyViewFilterContext(studyViewFilter), profileType);
  }

  public List<GenomicDataCountItem> getMutationCountsByGeneSpecific(
      StudyViewFilter studyViewFilter, List<GenomicDataFilter> genomicDataFilters) {
    StudyViewFilterContext filterContext = buildStudyViewFilterContext(studyViewFilter);
    List<GenomicDataCountItem> items = new ArrayList<>(genomicDataFilters.size());
    for (GenomicDataFilter filter : genomicDataFilters) {
      Map<String, Integer> counts =
          genomicDataUseCases.getMutationCountsUseCase().execute(filterContext, filter);
      items.add(createGenomicDataCountItemFromMutationCounts(filter, counts));
    }
    return List.copyOf(items);
  }

  public List<GenomicDataCountItem> getMutationTypeCountsByGeneSpecific(
      StudyViewFilter studyViewFilter,
      List<GenomicDataFilter> genomicDataFilters,
      boolean includeSampleIds) {
    return genomicDataUseCases
        .getMutationCountsByTypeUseCase()
        .execute(
            buildStudyViewFilterContext(studyViewFilter), genomicDataFilters, includeSampleIds);
  }

  public List<ClinicalData> getClinicalDataForXyPlot(
      StudyViewFilter studyViewFilter,
      List<String> attributeIds,
      boolean shouldFilterNonEmptyClinicalData) {
    return clinicalDataUseCases
        .getClinicalDataForXyPlotUseCase()
        .execute(
            buildStudyViewFilterContext(studyViewFilter),
            attributeIds,
            shouldFilterNonEmptyClinicalData);
  }

  public StudyViewFilterContext buildStudyViewFilterContext(StudyViewFilter studyViewFilter) {
    List<MolecularProfile> assayProfiles =
        genericAssayProfilesCache.get(
            ASSAY_PROFILES_CACHE_KEY,
            k -> genericAssayUseCases.getGenericAssayProfilesUseCase().execute());
    return StudyViewFilterFactory.make(
        studyViewFilter, assayProfiles != null ? assayProfiles : List.of());
  }

  private static List<ClinicalDataCountItem> groupClinicalDataCounts(
      List<ClinicalDataCount> counts) {
    if (counts == null || counts.isEmpty()) {
      return List.of();
    }
    Map<String, List<ClinicalDataCount>> byAttribute = new LinkedHashMap<>();
    for (ClinicalDataCount c : counts) {
      byAttribute.computeIfAbsent(c.attributeId(), k -> new ArrayList<>()).add(c);
    }
    List<ClinicalDataCountItem> items = new ArrayList<>(byAttribute.size());
    for (Map.Entry<String, List<ClinicalDataCount>> entry : byAttribute.entrySet()) {
      items.add(new ClinicalDataCountItem(entry.getKey(), List.copyOf(entry.getValue())));
    }
    return List.copyOf(items);
  }

  private static List<CaseListDataCount> mergeCaseListCounts(List<CaseListDataCount> rawCounts) {
    if (rawCounts == null || rawCounts.isEmpty()) {
      return List.of();
    }
    Map<String, String> labelByValue = new LinkedHashMap<>();
    Map<String, Long> sumByValue = new LinkedHashMap<>();
    for (CaseListDataCount c : rawCounts) {
      labelByValue.putIfAbsent(c.value(), c.label());
      sumByValue.merge(c.value(), c.count(), Long::sum);
    }
    List<CaseListDataCount> merged = new ArrayList<>(sumByValue.size());
    for (Map.Entry<String, Long> entry : sumByValue.entrySet()) {
      String val = entry.getKey();
      merged.add(new CaseListDataCount(labelByValue.get(val), val, entry.getValue()));
    }
    return List.copyOf(merged);
  }

  private static GenomicDataCountItem createGenomicDataCountItemFromMutationCounts(
      GenomicDataFilter filter, Map<String, Integer> counts) {
    int mutated = counts.getOrDefault("mutatedCount", 0);
    int notMutated = counts.getOrDefault("notMutatedCount", 0);
    int notProfiled = counts.getOrDefault("notProfiledCount", 0);
    List<GenomicDataCount> items =
        List.of(
            GenomicDataCount.simple("MUTATED", "Mutated", mutated),
            GenomicDataCount.simple("NOT_MUTATED", "Not Mutated", notMutated),
            GenomicDataCount.simple("NOT_PROFILED", "Not Profiled", notProfiled));
    return new GenomicDataCountItem(filter.hugoGeneSymbol(), filter.profileType(), items);
  }
}
