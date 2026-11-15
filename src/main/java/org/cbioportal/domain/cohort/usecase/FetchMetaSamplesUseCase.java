package org.cbioportal.domain.cohort.usecase;

import org.cbioportal.domain.cohort.SampleFilter;
import org.cbioportal.domain.cohort.repository.SampleRepository;
import org.cbioportal.domain.common.CountMeta;
import org.springframework.stereotype.Service;

@Service
public class FetchMetaSamplesUseCase {

  private final SampleRepository sampleRepository;

  public FetchMetaSamplesUseCase(SampleRepository sampleRepository) {
    this.sampleRepository = sampleRepository;
  }

  public CountMeta execute(SampleFilter sampleFilter) {
    if (sampleFilter.hasSampleListIds()) {
      return sampleRepository.fetchMetaSamplesBySampleListIds(sampleFilter.sampleListIds());
    }
    SampleFilter.ResolvedStudyAndSamples resolved = sampleFilter.resolveStudyAndSampleIds();
    return sampleRepository.fetchMetaSamples(resolved.distinctStudyIds(), resolved.sampleIds());
  }
}