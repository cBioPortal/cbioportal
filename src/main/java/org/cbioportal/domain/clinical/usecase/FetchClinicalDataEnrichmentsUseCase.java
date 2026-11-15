package org.cbioportal.domain.clinical.usecase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.ClinicalDataEnrichment;
import org.cbioportal.domain.clinical.CohortGroup;
import org.cbioportal.domain.clinical.GroupFilter;
import org.cbioportal.domain.clinical.repository.ClinicalAttributeRepository;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.clinical.util.ClinicalAttributeUtil;
import org.cbioportal.domain.clinical.util.ClinicalAttributeUtil.CategorizedClinicalAttributeIds;
import org.cbioportal.domain.clinical.util.ClinicalDataEnrichmentUtil;
import org.cbioportal.domain.clinical.util.ClinicalDataEnrichmentUtil.GroupCategoricalCounts;
import org.cbioportal.domain.clinical.util.ClinicalDataEnrichmentUtil.GroupNumericalData;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.stereotype.Service;

@Service
public class FetchClinicalDataEnrichmentsUseCase {

  private final SampleRepository sampleRepository;
  private final ClinicalDataRepository clinicalDataRepository;
  private final ClinicalAttributeRepository clinicalAttributeRepository;

  public FetchClinicalDataEnrichmentsUseCase(
      SampleRepository sampleRepository,
      ClinicalDataRepository clinicalDataRepository,
      ClinicalAttributeRepository clinicalAttributeRepository) {
    this.sampleRepository = sampleRepository;
    this.clinicalDataRepository = clinicalDataRepository;
    this.clinicalAttributeRepository = clinicalAttributeRepository;
  }

  public List<ClinicalDataEnrichment> execute(GroupFilter groupFilter) {
    if (groupFilter == null || groupFilter.groups() == null || groupFilter.groups().isEmpty()) {
      return List.of();
    }

    List<String> allStudyIds =
        groupFilter.groups().stream()
            .filter(Objects::nonNull)
            .flatMap(g -> g.sampleIdentifiers().stream().map(SampleIdentifier::studyId))
            .toList();

    List<String> allSampleIds =
        groupFilter.groups().stream()
            .filter(Objects::nonNull)
            .flatMap(g -> g.sampleIdentifiers().stream().map(SampleIdentifier::sampleId))
            .toList();

    List<Sample> samples =
        sampleRepository.fetchSamples(allStudyIds, allSampleIds, ProjectionType.SUMMARY);

    Map<String, Sample> sampleLookup = new HashMap<>(samples.size() * 2);
    for (Sample sample : samples) {
      sampleLookup.put(sample.studyId() + "_" + sample.sampleId(), sample);
    }

    List<List<Sample>> groupedSamples =
        groupFilter.groups().stream()
            .filter(Objects::nonNull)
            .map(
                (CohortGroup group) ->
                    group.sampleIdentifiers().stream()
                        .map(id -> sampleLookup.get(id.toCompositeClickHouseKey()))
                        .filter(Objects::nonNull)
                        .toList())
            .filter(valid -> !valid.isEmpty())
            .toList();

    if (groupedSamples.size() < 2) {
      return List.of();
    }

    List<String> distinctStudyIds =
        samples.stream().map(Sample::studyId).distinct().toList();

    List<ClinicalAttribute> allAttributes =
        clinicalAttributeRepository.getClinicalAttributesForStudiesDetailed(distinctStudyIds);

    Map<String, ClinicalAttribute> uniqueAttrMap = new LinkedHashMap<>();
    for (ClinicalAttribute attr : allAttributes) {
      uniqueAttrMap.put(attr.attrId() + ":" + attr.patientAttribute(), attr);
    }
    List<ClinicalAttribute> uniqueAttributes = List.copyOf(uniqueAttrMap.values());

    List<ClinicalDataEnrichment> enrichments = new ArrayList<>();

    List<ClinicalAttribute> numericalAttributes =
        uniqueAttributes.stream().filter(a -> "NUMBER".equals(a.datatype())).toList();
    if (!numericalAttributes.isEmpty()) {
      enrichments.addAll(processNumericalData(numericalAttributes, groupedSamples));
    }

    List<ClinicalAttribute> categoricalAttributes =
        uniqueAttributes.stream().filter(a -> "STRING".equals(a.datatype())).toList();
    if (!categoricalAttributes.isEmpty()) {
      enrichments.addAll(processCategoricalData(categoricalAttributes, groupedSamples));
    }

    return enrichments;
  }

  private List<ClinicalDataEnrichment> processNumericalData(
      List<ClinicalAttribute> numericalAttributes, List<List<Sample>> groupedSamples) {
    CategorizedClinicalAttributeIds categorized =
        ClinicalAttributeUtil.categorizeClinicalAttributes(numericalAttributes);
    Set<String> patientAttrIdSet = new HashSet<>(categorized.patientAttributeIds());

    Map<String, Map<String, Double>> allNumericalDataBySample =
        fetchAllNumericalData(
            groupedSamples,
            categorized.sampleAttributeIds(),
            categorized.patientAttributeIds(),
            categorized.conflictingAttributeIds());

    List<GroupNumericalData> dataByGroup = new ArrayList<>(groupedSamples.size());
    for (List<Sample> groupSamples : groupedSamples) {
      Map<String, List<Double>> groupDataByAttribute = new HashMap<>();
      Map<String, Set<String>> processedPatientsPerAttribute = new HashMap<>();

      for (Sample sample : groupSamples) {
        String sampleUniqueId = buildSampleUniqueId(sample);
        String patientUniqueId = buildPatientUniqueId(sample);
        Map<String, Double> sampleData = allNumericalDataBySample.get(sampleUniqueId);
        if (sampleData == null) {
          continue;
        }
        for (Map.Entry<String, Double> entry : sampleData.entrySet()) {
          String attrId = entry.getKey();
          Double val = entry.getValue();
          if (patientAttrIdSet.contains(attrId)) {
            Set<String> seenPatients =
                processedPatientsPerAttribute.computeIfAbsent(attrId, k -> new HashSet<>());
            if (seenPatients.add(patientUniqueId)) {
              groupDataByAttribute.computeIfAbsent(attrId, k -> new ArrayList<>()).add(val);
            }
          } else {
            groupDataByAttribute.computeIfAbsent(attrId, k -> new ArrayList<>()).add(val);
          }
        }
      }
      dataByGroup.add(new GroupNumericalData(groupDataByAttribute));
    }

    return ClinicalDataEnrichmentUtil.performKruskalWallisTest(
        numericalAttributes, dataByGroup);
  }

  private List<ClinicalDataEnrichment> processCategoricalData(
      List<ClinicalAttribute> categoricalAttributes, List<List<Sample>> groupedSamples) {
    CategorizedClinicalAttributeIds categorized =
        ClinicalAttributeUtil.categorizeClinicalAttributes(categoricalAttributes);

    List<GroupCategoricalCounts> countsByGroup = new ArrayList<>(groupedSamples.size());
    for (List<Sample> groupSamples : groupedSamples) {
      List<String> sampleUniqueIds =
          groupSamples.stream()
              .map(FetchClinicalDataEnrichmentsUseCase::buildSampleUniqueId)
              .toList();
      List<String> patientUniqueIds =
          groupSamples.stream()
              .map(FetchClinicalDataEnrichmentsUseCase::buildPatientUniqueId)
              .distinct()
              .toList();

      List<ClinicalDataCountItem> groupCounts =
          clinicalDataRepository.getClinicalDataCountsForEnrichments(
              sampleUniqueIds,
              patientUniqueIds,
              categorized.sampleAttributeIds(),
              categorized.patientAttributeIds(),
              categorized.conflictingAttributeIds());

      Map<String, ClinicalDataCountItem> byAttr =
          groupCounts.stream()
              .collect(
                  Collectors.toMap(
                      ClinicalDataCountItem::attributeId, item -> item, (a, b) -> a));
      countsByGroup.add(new GroupCategoricalCounts(byAttr));
    }

    return ClinicalDataEnrichmentUtil.performChiSquaredTest(
        categoricalAttributes, countsByGroup);
  }

  private Map<String, Map<String, Double>> fetchAllNumericalData(
      List<List<Sample>> groupedSamples,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds) {
    List<String> allSampleUniqueIds =
        groupedSamples.stream()
            .flatMap(List::stream)
            .map(FetchClinicalDataEnrichmentsUseCase::buildSampleUniqueId)
            .distinct()
            .toList();
    List<String> allPatientUniqueIds =
        groupedSamples.stream()
            .flatMap(List::stream)
            .map(FetchClinicalDataEnrichmentsUseCase::buildPatientUniqueId)
            .distinct()
            .toList();

    Map<String, List<String>> patientToSampleIds = new HashMap<>();
    for (List<Sample> group : groupedSamples) {
      for (Sample sample : group) {
        patientToSampleIds
            .computeIfAbsent(buildPatientUniqueId(sample), k -> new ArrayList<>())
            .add(buildSampleUniqueId(sample));
      }
    }

    List<ClinicalData> allClinicalData =
        clinicalDataRepository.fetchClinicalDataSummaryForEnrichments(
            allSampleUniqueIds,
            allPatientUniqueIds,
            sampleAttributeIds,
            patientAttributeIds,
            conflictingAttributeIds);

    Map<String, Map<String, Double>> result = new HashMap<>();
    for (ClinicalData data : allClinicalData) {
      Double parsed = tryParseDouble(data.attrValue());
      if (parsed == null) {
        continue;
      }
      if (data.sampleId() == null) {
        String patientUniqueId = data.studyId() + "_" + data.patientId();
        List<String> mappedSampleIds = patientToSampleIds.get(patientUniqueId);
        if (mappedSampleIds != null) {
          for (String sId : mappedSampleIds) {
            result.computeIfAbsent(sId, k -> new HashMap<>()).put(data.attrId(), parsed);
          }
        }
      } else {
        String sampleUniqueId = data.studyId() + "_" + data.sampleId();
        result.computeIfAbsent(sampleUniqueId, k -> new HashMap<>()).put(data.attrId(), parsed);
      }
    }
    return result;
  }

  private static Double tryParseDouble(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      double d = Double.parseDouble(raw);
      return Double.isFinite(d) ? d : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static String buildSampleUniqueId(Sample sample) {
    return sample.studyId() + "_" + sample.sampleId();
  }

  private static String buildPatientUniqueId(Sample sample) {
    return sample.studyId() + "_" + sample.patientId();
  }
}