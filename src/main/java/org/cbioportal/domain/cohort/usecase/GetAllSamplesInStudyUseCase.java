package org.cbioportal.domain.cohort.usecase;

import java.util.List;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.stereotype.Service;

@Service
public class GetAllSamplesInStudyUseCase {

  private final SampleRepository sampleRepository;
  private final StudyRepository studyRepository;

  public GetAllSamplesInStudyUseCase(
      SampleRepository sampleRepository, StudyRepository studyRepository) {
    this.sampleRepository = sampleRepository;
    this.studyRepository = studyRepository;
  }

  public List<Sample> execute(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (!studyRepository.existsByStudyId(studyId)) {
      throw new StudyNotFoundException(studyId);
    }
    return sampleRepository.getAllSamplesInStudy(
        studyId, projection, pageSize, pageNumber, sortBy, direction);
  }
}
