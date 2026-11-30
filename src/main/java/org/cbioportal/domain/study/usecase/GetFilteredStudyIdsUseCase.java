package org.cbioportal.domain.study.usecase;

import java.util.List;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetFilteredStudyIdsUseCase {

  private final StudyRepository studyRepository;

  public GetFilteredStudyIdsUseCase(StudyRepository studyRepository) {
    this.studyRepository = studyRepository;
  }

  public List<String> execute(StudyViewFilterContext studyViewFilterContext) {
    return studyRepository.getFilteredStudyIds(studyViewFilterContext);
  }
}
