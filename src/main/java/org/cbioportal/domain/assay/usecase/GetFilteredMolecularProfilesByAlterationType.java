package org.cbioportal.domain.assay.usecase;

import java.util.List;
import org.cbioportal.domain.assay.repository.GenericAssayRepository;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetFilteredMolecularProfilesByAlterationType {

  private final GenericAssayRepository genericAssayRepository;

  public GetFilteredMolecularProfilesByAlterationType(
      GenericAssayRepository genericAssayRepository) {
    this.genericAssayRepository = genericAssayRepository;
  }

  public List<MolecularProfile> execute(
      StudyViewFilterContext studyViewFilterContext, String alterationType) {
    return genericAssayRepository.getFilteredMolecularProfilesByAlterationType(
        studyViewFilterContext, alterationType);
  }
}
