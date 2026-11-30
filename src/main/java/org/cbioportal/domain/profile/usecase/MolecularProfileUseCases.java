package org.cbioportal.domain.profile.usecase;

import java.util.Collection;
import java.util.List;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.exception.MolecularProfileNotFoundException;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.profile.repository.MolecularProfileRepository;
import org.springframework.stereotype.Service;

@Service
public class MolecularProfileUseCases {

  private final MolecularProfileRepository molecularProfileRepository;

  public MolecularProfileUseCases(MolecularProfileRepository molecularProfileRepository) {
    this.molecularProfileRepository = molecularProfileRepository;
  }

  public MolecularProfile getMolecularProfile(
      String molecularProfileId, ProjectionType projection) {
    return molecularProfileRepository
        .getMolecularProfile(molecularProfileId, projection)
        .orElseThrow(() -> new MolecularProfileNotFoundException(molecularProfileId));
  }

  public List<MolecularProfile> fetchMolecularProfiles(
      Collection<String> molecularProfileIds, ProjectionType projection) {
    return molecularProfileRepository.getMolecularProfiles(molecularProfileIds, projection);
  }

  public CountMeta fetchMetaMolecularProfiles(Collection<String> molecularProfileIds) {
    return molecularProfileRepository.getMetaMolecularProfiles(molecularProfileIds);
  }

  public List<MolecularProfile> getAllMolecularProfilesInStudies(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    return molecularProfileRepository.getAllMolecularProfilesInStudies(
        studyIds, projection, pageSize, pageNumber, sortBy, direction);
  }

  public CountMeta getMetaMolecularProfilesInStudies(Collection<String> studyIds) {
    return molecularProfileRepository.getMetaMolecularProfilesInStudies(studyIds);
  }
}
