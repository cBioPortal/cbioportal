package org.cbioportal.domain.cohort;

import java.io.Serializable;
import java.util.List;
import org.cbioportal.domain.study.CancerStudyMetadata;

public record SampleList(
    int listId,
    String sampleListId,
    int cancerStudyId,
    String studyId,
    SampleListCategory category,
    String name,
    String description,
    List<String> sampleIds,
    CancerStudyMetadata cancerStudy)
    implements Serializable {

  public static SampleList idOnly(int listId, String sampleListId) {
    return new SampleList(listId, sampleListId, 0, null, null, null, null, List.of(), null);
  }

  public SampleList withSampleIds(List<String> attachedSampleIds) {
    return new SampleList(
        listId,
        sampleListId,
        cancerStudyId,
        studyId,
        category,
        name,
        description,
        attachedSampleIds == null ? List.of() : List.copyOf(attachedSampleIds),
        cancerStudy);
  }
}
