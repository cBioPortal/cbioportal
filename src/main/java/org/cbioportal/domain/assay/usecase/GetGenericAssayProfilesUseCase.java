package org.cbioportal.domain.assay.usecase;

import java.util.List;
import org.cbioportal.domain.assay.repository.GenericAssayRepository;
import org.cbioportal.domain.profile.MolecularProfile;
import org.springframework.stereotype.Service;

@Service
public class GetGenericAssayProfilesUseCase {

  private final GenericAssayRepository repository;

  public GetGenericAssayProfilesUseCase(GenericAssayRepository repository) {
    this.repository = repository;
  }

  public List<MolecularProfile> execute() {
    return repository.getGenericAssayProfiles();
  }
}
