package org.cbioportal.domain.genomic.mutation.usecase;

import java.util.List;
import org.cbioportal.domain.genomic.mutation.MutationMeta;
import org.cbioportal.domain.genomic.mutation.MutationMultipleStudyFilter;
import org.cbioportal.domain.genomic.mutation.repository.MutationRepository;
import org.cbioportal.domain.genomic.mutation.util.MutationUtil;
import org.springframework.stereotype.Service;

@Service
public class FetchMetaMutationsUseCase {

  private final MutationRepository mutationRepository;

  public FetchMetaMutationsUseCase(MutationRepository mutationRepository) {
    this.mutationRepository = mutationRepository;
  }

  public MutationMeta execute(MutationMultipleStudyFilter filter) {
    if (filter.hasMolecularProfileIds()) {
      return mutationRepository.getMetaMutationsInMultipleMolecularProfiles(
          filter.molecularProfileIds(), null, filter.entrezGeneIds());
    }
    List<String> molecularProfileIds =
        MutationUtil.extractMolecularProfileIds(filter.sampleMolecularIdentifiers());
    List<String> sampleIds = MutationUtil.extractSampleIds(filter.sampleMolecularIdentifiers());
    return mutationRepository.getMetaMutationsInMultipleMolecularProfiles(
        molecularProfileIds, sampleIds, filter.entrezGeneIds());
  }
}
