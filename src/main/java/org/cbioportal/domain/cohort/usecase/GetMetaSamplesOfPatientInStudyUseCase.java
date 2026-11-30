package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.repository.PatientRepository;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.exception.PatientNotFoundException;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.stereotype.Service;

@Service
public class GetMetaSamplesOfPatientInStudyUseCase {

  private final SampleRepository sampleRepository;
  private final PatientRepository patientRepository;
  private final StudyRepository studyRepository;

  public GetMetaSamplesOfPatientInStudyUseCase(
      SampleRepository sampleRepository,
      PatientRepository patientRepository,
      StudyRepository studyRepository) {
    this.sampleRepository = sampleRepository;
    this.patientRepository = patientRepository;
    this.studyRepository = studyRepository;
  }

  public CountMeta execute(String studyId, String patientId) {
    if (!studyRepository.existsByStudyId(studyId)) {
      throw new StudyNotFoundException(studyId);
    }
    if (!patientRepository.existsInStudy(studyId, patientId)) {
      throw new PatientNotFoundException(studyId, patientId);
    }
    return sampleRepository.getMetaSamplesOfPatientInStudy(studyId, patientId);
  }
}
