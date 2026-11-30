package org.cbioportal.domain.clinical.repository;

import java.util.Collection;
import java.util.List;
import org.cbioportal.domain.clinical.ClinicalEvent;
import org.cbioportal.domain.clinical.ClinicalEventData;
import org.cbioportal.domain.clinical.ClinicalEventTypeCount;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface ClinicalEventRepository {

  List<ClinicalEventTypeCount> getClinicalEventTypeCounts(
      StudyViewFilterContext studyViewFilterContext);

  List<ClinicalEvent> getPatientClinicalEvents(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaPatientClinicalEvents(String studyId, String patientId);

  List<ClinicalEvent> getStudyClinicalEvents(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaStudyClinicalEvents(String studyId);

  List<ClinicalEventData> getDataOfClinicalEvents(Collection<Integer> clinicalEventIds);
}
