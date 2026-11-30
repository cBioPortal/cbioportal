package org.cbioportal.domain.cohort.usecase;

import java.util.List;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.repository.PatientRepository;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.exception.PatientNotFoundException;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.stereotype.Service;

@Service
public class GetAllSamplesOfPatientInStudyUseCase {

  private final SampleRepository sampleRepository;
  private final PatientRepository patientRepository;
  private final StudyRepository studyRepository;

  public GetAllSamplesOfPatientInStudyUseCase(
      SampleRepository sampleRepository,
      PatientRepository patientRepository,
      StudyRepository studyRepository) {
    this.sampleRepository = sampleRepository;
    this.patientRepository = patientRepository;
    this.studyRepository = studyRepository;
  }

  public List<Sample> execute(
      String studyId,
      String patientId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (!studyRepository.existsByStudyId(studyId)) {
      throw new StudyNotFoundException(studyId);
    }
    if (!patientRepository.existsInStudy(studyId, patientId)) {
      throw new PatientNotFoundException(studyId, patientId);
    }
    return sampleRepository.getAllSamplesOfPatientInStudy(
        studyId, patientId, projection, pageSize, pageNumber, sortBy, direction);
  }
}
