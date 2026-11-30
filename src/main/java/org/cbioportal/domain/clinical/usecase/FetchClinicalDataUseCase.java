package org.cbioportal.domain.clinical.usecase;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataMultiStudyFilter;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.stereotype.Service;

@Service
public class FetchClinicalDataUseCase {

  private final ClinicalDataRepository clinicalDataRepository;

  public FetchClinicalDataUseCase(ClinicalDataRepository clinicalDataRepository) {
    this.clinicalDataRepository = clinicalDataRepository;
  }

  public List<ClinicalData> execute(
      ClinicalDataMultiStudyFilter filter,
      ClinicalDataType clinicalDataType,
      ProjectionType projectionType) {
    List<String> uniqueIds = filter.compositeUniqueIds();
    List<String> attributeIds = filter.attributeIds();
    List<String> studyIds = filter.distinctStudyIds();

    return switch (projectionType) {
      case ID ->
          clinicalDataRepository.fetchClinicalDataId(
              uniqueIds, attributeIds, studyIds, clinicalDataType);
      case SUMMARY ->
          clinicalDataRepository.fetchClinicalDataSummary(
              uniqueIds, attributeIds, studyIds, clinicalDataType);
      case DETAILED ->
          clinicalDataRepository.fetchClinicalDataDetailed(
              uniqueIds, attributeIds, studyIds, clinicalDataType);
      case META -> List.of();
    };
  }

  public Stream<ClinicalData> stream(
      ClinicalDataMultiStudyFilter filter,
      ClinicalDataType clinicalDataType,
      ProjectionType projectionType) {
    List<String> uniqueIds = filter.compositeUniqueIds();
    List<String> attributeIds = filter.attributeIds();
    List<String> studyIds = filter.distinctStudyIds();

    return switch (projectionType) {
      case DETAILED ->
          clinicalDataRepository.streamClinicalDataDetailed(
              uniqueIds, attributeIds, studyIds, clinicalDataType);
      case SUMMARY ->
          clinicalDataRepository.streamClinicalDataSummary(
              uniqueIds, attributeIds, studyIds, clinicalDataType);
      case ID ->
          clinicalDataRepository
              .fetchClinicalDataId(uniqueIds, attributeIds, studyIds, clinicalDataType)
              .stream();
      case META -> Stream.empty();
    };
  }
}
