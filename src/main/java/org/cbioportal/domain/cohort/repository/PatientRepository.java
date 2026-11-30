package org.cbioportal.domain.cohort.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.cbioportal.domain.cohort.CaseListDataCount;
import org.cbioportal.domain.cohort.Patient;
import org.cbioportal.domain.cohort.PatientIdentifier;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface PatientRepository {

  int getFilteredPatientCount(StudyViewFilterContext studyViewFilterContext);

  List<CaseListDataCount> getCaseListDataCounts(StudyViewFilterContext studyViewFilterContext);

  Optional<Patient> getPatientInStudy(String studyId, String patientId, ProjectionType projection);

  boolean existsInStudy(String studyId, String patientId);

  List<Patient> getPatients(
      Collection<String> studyIds,
      Collection<PatientIdentifier> patientIdentifiers,
      String keyword,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaPatients(
      Collection<String> studyIds,
      Collection<PatientIdentifier> patientIdentifiers,
      String keyword);

  List<Patient> getPatientsOfSamples(Collection<SampleIdentifier> sampleIdentifiers);
}
