package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.exception.SampleNotFoundException;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.stereotype.Service;

@Service
public class GetSampleInStudyUseCase {

  private final SampleRepository sampleRepository;
  private final StudyRepository studyRepository;

  public GetSampleInStudyUseCase(
      SampleRepository sampleRepository, StudyRepository studyRepository) {
    this.sampleRepository = sampleRepository;
    this.studyRepository = studyRepository;
  }

  public Sample execute(String studyId, String sampleId) {
    if (!studyRepository.existsByStudyId(studyId)) {
      throw new StudyNotFoundException(studyId);
    }
    return sampleRepository
        .getSampleInStudy(studyId, sampleId)
        .orElseThrow(() -> new SampleNotFoundException(studyId, sampleId));
  }
}
