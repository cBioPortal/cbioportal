package org.cbioportal.domain.cohort.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.cohort.SampleList;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;

public interface SampleListRepository {

  List<SampleList> getAllSampleLists(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaSampleLists(String studyId);

  Optional<SampleList> getSampleList(String sampleListId, ProjectionType projection);

  List<SampleList> getSampleLists(
      Collection<String> sampleListIds, ProjectionType projection);

  List<String> getAllSampleIdsInSampleList(String sampleListId);

  Map<Integer, List<String>> getSampleIdsByListIds(Collection<Integer> listIds);
}