package org.cbioportal.domain.study.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.CancerType;
import org.cbioportal.domain.study.ResourceCount;
import org.cbioportal.domain.study.StudyStatusRecord;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface StudyRepository {

  List<CancerStudyMetadata> getCancerStudiesMetadata(SortAndSearchCriteria sortAndSearchCriteria);

  List<CancerStudyMetadata> getCancerStudiesMetadataSummary(
      SortAndSearchCriteria sortAndSearchCriteria);

  Optional<CancerStudyMetadata> getCancerStudyMetadata(String studyId);

  boolean existsByStudyId(String studyId);

  List<String> getFilteredStudyIds(StudyViewFilterContext studyViewFilterContext);

  List<ResourceCount> getResourceCountsForAllStudies();

  List<CancerType> getAllCancerTypes();

  Map<String, StudyStatusRecord> getAllStudyStatuses();
}
