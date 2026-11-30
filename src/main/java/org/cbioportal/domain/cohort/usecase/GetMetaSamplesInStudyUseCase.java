package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.stereotype.Service;

@Service
public class GetMetaSamplesInStudyUseCase {

  private final SampleRepository sampleRepository;
  private final StudyRepository studyRepository;

  public GetMetaSamplesInStudyUseCase(
      SampleRepository sampleRepository, StudyRepository studyRepository) {
    this.sampleRepository = sampleRepository;
    this.studyRepository = studyRepository;
  }

  public CountMeta execute(String studyId) {
    if (!studyRepository.existsByStudyId(studyId)) {
      throw new StudyNotFoundException(studyId);
    }
    return sampleRepository.getMetaSamplesInStudy(studyId);
  }
}
