package org.cbioportal.domain.clinical.usecase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.usecase.GetFilteredSamplesUseCase;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetClinicalDataForXyPlotUseCase {

  private final GetPatientClinicalDataUseCase getPatientClinicalDataUseCase;
  private final GetSampleClinicalDataUseCase getSampleClinicalDataUseCase;
  private final GetFilteredSamplesUseCase getFilteredSamplesUseCase;

  public GetClinicalDataForXyPlotUseCase(
      GetPatientClinicalDataUseCase getPatientClinicalDataUseCase,
      GetSampleClinicalDataUseCase getSampleClinicalDataUseCase,
      GetFilteredSamplesUseCase getFilteredSamplesUseCase) {
    this.getPatientClinicalDataUseCase = getPatientClinicalDataUseCase;
    this.getSampleClinicalDataUseCase = getSampleClinicalDataUseCase;
    this.getFilteredSamplesUseCase = getFilteredSamplesUseCase;
  }

  public List<ClinicalData> execute(
      StudyViewFilterContext studyViewFilterContext,
      List<String> attributeIds,
      boolean shouldFilterNonEmptyClinicalData) {
    List<ClinicalData> sampleClinicalDataList =
        getSampleClinicalDataUseCase.execute(studyViewFilterContext, attributeIds);
    List<ClinicalData> patientClinicalDataList =
        getPatientClinicalDataUseCase.execute(studyViewFilterContext, attributeIds);

    List<Sample> samples =
        patientClinicalDataList.isEmpty()
            ? List.of()
            : getFilteredSamplesUseCase.execute(studyViewFilterContext);

    if (shouldFilterNonEmptyClinicalData) {
      sampleClinicalDataList = filterNonEmpty(sampleClinicalDataList);
      patientClinicalDataList = filterNonEmpty(patientClinicalDataList);
    }

    if (patientClinicalDataList.isEmpty()) {
      return sampleClinicalDataList;
    }

    return Stream.concat(
            sampleClinicalDataList.stream(),
            convertPatientToSampleClinicalData(patientClinicalDataList, samples).stream())
        .toList();
  }

  private static List<ClinicalData> filterNonEmpty(List<ClinicalData> dataList) {
    return dataList.stream()
        .filter(d -> d.attrValue() != null && !d.attrValue().isEmpty())
        .toList();
  }

  private static List<ClinicalData> convertPatientToSampleClinicalData(
      List<ClinicalData> patientClinicalDataList, List<Sample> samples) {
    Map<String, Map<String, List<Sample>>> patientToSamples =
        samples.stream()
            .collect(
                Collectors.groupingBy(
                    Sample::patientId, Collectors.groupingBy(Sample::studyId)));

    List<ClinicalData> converted = new ArrayList<>();
    for (ClinicalData d : patientClinicalDataList) {
      Map<String, List<Sample>> samplesByStudy = patientToSamples.get(d.patientId());
      if (samplesByStudy == null) {
        continue;
      }
      List<Sample> samplesForPatient = samplesByStudy.get(d.studyId());
      if (samplesForPatient == null) {
        continue;
      }
      for (Sample s : samplesForPatient) {
        converted.add(
            ClinicalData.summary(
                s.internalId(),
                s.sampleId(),
                d.patientId(),
                d.studyId(),
                d.attrId(),
                d.attrValue()));
      }
    }
    return converted;
  }
}