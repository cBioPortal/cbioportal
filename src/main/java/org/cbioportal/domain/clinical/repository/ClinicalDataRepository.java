package org.cbioportal.domain.clinical.repository;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface ClinicalDataRepository {

  List<ClinicalData> getPatientClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes);

  Stream<ClinicalData> streamPatientClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes);

  List<ClinicalData> getSampleClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes);

  Stream<ClinicalData> streamSampleClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes);

  List<ClinicalDataCountItem> getClinicalDataCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds);

  List<ClinicalDataCountItem> getClinicalDataCountsForEnrichments(
      List<String> sampleUniqueIds,
      List<String> patientUniqueIds,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds);

  List<ClinicalData> fetchClinicalDataId(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);

  List<ClinicalData> fetchClinicalDataSummary(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);

  Stream<ClinicalData> streamClinicalDataSummary(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);

  List<ClinicalData> fetchClinicalDataSummaryForEnrichments(
      List<String> sampleUniqueIds,
      List<String> patientUniqueIds,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds);

  List<ClinicalData> fetchClinicalDataDetailed(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);

  Stream<ClinicalData> streamClinicalDataDetailed(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);

  int fetchClinicalDataMeta(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType);
}
