package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetFilteredSamplesCountUseCase {

  private final SampleRepository sampleRepository;

  public GetFilteredSamplesCountUseCase(SampleRepository sampleRepository) {
    this.sampleRepository = sampleRepository;
  }

  public int execute(StudyViewFilterContext studyViewFilterContext) {
    return sampleRepository.getFilteredSamplesCount(studyViewFilterContext);
  }
}
