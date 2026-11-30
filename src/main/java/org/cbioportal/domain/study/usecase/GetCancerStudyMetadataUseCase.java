package org.cbioportal.domain.study.usecase;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.common.exception.StudyNotFoundException;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.ResourceCount;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.stereotype.Service;

@Service
public class GetCancerStudyMetadataUseCase {

  private static final String READ_OR_LIST_PERMISSION_SPEL =
      "hasPermission(filterObject, 'READ') or "
          + "(T(java.lang.Boolean).parseBoolean("
          + "@environment.getProperty('skin.home_page.show_unauthorized_studies', 'false')) "
          + "and hasPermission(filterObject, 'LIST'))";

  private final StudyRepository studyRepository;

  public GetCancerStudyMetadataUseCase(StudyRepository studyRepository) {
    this.studyRepository = studyRepository;
  }

  @PostFilter(READ_OR_LIST_PERMISSION_SPEL)
  public List<CancerStudyMetadata> execute(
      ProjectionType projectionType, SortAndSearchCriteria sortAndSearchCriteria) {
    List<CancerStudyMetadata> studies =
        switch (projectionType) {
          case DETAILED -> studyRepository.getCancerStudiesMetadata(sortAndSearchCriteria);
          case SUMMARY, META ->
              studyRepository.getCancerStudiesMetadataSummary(sortAndSearchCriteria);
          case ID -> List.of();
        };

    if (projectionType == ProjectionType.META || projectionType == ProjectionType.ID) {
      return studies;
    }

    List<ResourceCount> resourceCounts = getResourceCountsForAllStudies(projectionType);
    Map<String, List<ResourceCount>> countsByStudyId =
        resourceCounts.stream()
            .collect(Collectors.groupingBy(ResourceCount::cancerStudyIdentifier));

    return studies.stream()
        .map(
            metadata ->
                metadata.withResourceCounts(
                    countsByStudyId.getOrDefault(metadata.cancerStudyIdentifier(), List.of())))
        .toList();
  }

  public CancerStudyMetadata getStudy(String studyId) {
    CancerStudyMetadata metadata =
        studyRepository
            .getCancerStudyMetadata(studyId)
            .orElseThrow(() -> new StudyNotFoundException(studyId));
    List<ResourceCount> resourceCounts =
        studyRepository.getResourceCountsForAllStudies().stream()
            .filter(rc -> studyId.equals(rc.cancerStudyIdentifier()))
            .toList();
    return metadata.withResourceCounts(resourceCounts);
  }

  public List<ResourceCount> getResourceCountsForAllStudies(ProjectionType projectionType) {
    return switch (projectionType) {
      case DETAILED, SUMMARY -> studyRepository.getResourceCountsForAllStudies();
      case ID, META -> List.of();
    };
  }
}
