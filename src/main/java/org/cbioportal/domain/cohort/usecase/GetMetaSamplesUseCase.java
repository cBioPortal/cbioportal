package org.cbioportal.domain.cohort.usecase;

import java.util.List;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.CountMeta;
import org.springframework.stereotype.Service;

@Service
public class GetMetaSamplesUseCase {

  private final SampleRepository sampleRepository;

  public GetMetaSamplesUseCase(SampleRepository sampleRepository) {
    this.sampleRepository = sampleRepository;
  }

  public CountMeta execute(String keyword, List<String> studyIds) {
    return sampleRepository.getMetaSamples(keyword, studyIds);
  }
}
