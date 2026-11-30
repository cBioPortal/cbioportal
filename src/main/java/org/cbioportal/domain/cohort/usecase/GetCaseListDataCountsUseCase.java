package org.cbioportal.domain.cohort.usecase;

import java.util.List;
import org.cbioportal.domain.cohort.CaseListDataCount;
import org.cbioportal.domain.cohort.repository.PatientRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetCaseListDataCountsUseCase {

  private final PatientRepository patientRepository;

  public GetCaseListDataCountsUseCase(PatientRepository patientRepository) {
    this.patientRepository = patientRepository;
  }

  public List<CaseListDataCount> execute(StudyViewFilterContext studyViewFilterContext) {
    return patientRepository.getCaseListDataCounts(studyViewFilterContext);
  }
}
