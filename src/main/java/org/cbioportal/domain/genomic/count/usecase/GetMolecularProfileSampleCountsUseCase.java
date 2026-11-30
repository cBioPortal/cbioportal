package org.cbioportal.domain.genomic.count.usecase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.genomic.count.GenomicDataCount;
import org.cbioportal.domain.genomic.count.repository.GenomicDataRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetMolecularProfileSampleCountsUseCase {

  private final GenomicDataRepository genomicDataRepository;

  public GetMolecularProfileSampleCountsUseCase(GenomicDataRepository genomicDataRepository) {
    this.genomicDataRepository = genomicDataRepository;
  }

  public List<GenomicDataCount> execute(StudyViewFilterContext studyViewFilterContext) {
    List<GenomicDataCount> rawCounts =
        genomicDataRepository.getMolecularProfileSampleCounts(studyViewFilterContext);
    return mergeGenomicDataCounts(rawCounts);
  }

  private static List<GenomicDataCount> mergeGenomicDataCounts(List<GenomicDataCount> rawCounts) {
    if (rawCounts == null || rawCounts.isEmpty()) {
      return List.of();
    }
    Map<String, String> labelByValue = new LinkedHashMap<>();
    Map<String, Integer> sumByValue = new LinkedHashMap<>();

    for (GenomicDataCount item : rawCounts) {
      labelByValue.putIfAbsent(item.value(), item.label());
      sumByValue.merge(item.value(), item.count(), Integer::sum);
    }

    List<GenomicDataCount> merged = new ArrayList<>(sumByValue.size());
    for (Map.Entry<String, Integer> entry : sumByValue.entrySet()) {
      String val = entry.getKey();
      merged.add(GenomicDataCount.simple(val, labelByValue.get(val), entry.getValue()));
    }
    return List.copyOf(merged);
  }
}
