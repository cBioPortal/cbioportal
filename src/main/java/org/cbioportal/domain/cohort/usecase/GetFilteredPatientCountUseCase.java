package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.repository.PatientRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetFilteredPatientCountUseCase {

  private final PatientRepository patientRepository;

  public GetFilteredPatientCountUseCase(PatientRepository patientRepository) {
    this.patientRepository = patientRepository;
  }

  public int execute(StudyViewFilterContext studyViewFilterContext) {
    return patientRepository.getFilteredPatientCount(studyViewFilterContext);
  }
}
