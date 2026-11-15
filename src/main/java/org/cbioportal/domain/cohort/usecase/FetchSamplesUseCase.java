package org.cbioportal.domain.cohort.usecase;

import java.util.List;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.SampleFilter;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.stereotype.Service;

@Service
public class FetchSamplesUseCase {

  private final SampleRepository sampleRepository;

  public FetchSamplesUseCase(SampleRepository sampleRepository) {
    this.sampleRepository = sampleRepository;
  }

  public List<Sample> execute(SampleFilter sampleFilter, ProjectionType projection) {
    if (sampleFilter.hasSampleListIds()) {
      return sampleRepository.fetchSamplesBySampleListIds(
          sampleFilter.sampleListIds(), projection);
    }
    SampleFilter.ResolvedStudyAndSamples resolved = sampleFilter.resolveStudyAndSampleIds();
    return sampleRepository.fetchSamples(
        resolved.distinctStudyIds(), resolved.sampleIds(), projection);
  }
}