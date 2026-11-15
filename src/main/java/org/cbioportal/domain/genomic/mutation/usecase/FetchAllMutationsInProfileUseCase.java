package org.cbioportal.domain.genomic.mutation.usecase;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.mutation.Mutation;
import org.cbioportal.domain.genomic.mutation.MutationMultipleStudyFilter;
import org.cbioportal.domain.genomic.mutation.MutationQueryOptions;
import org.cbioportal.domain.genomic.mutation.repository.MutationRepository;
import org.cbioportal.domain.genomic.mutation.util.MutationUtil;
import org.springframework.stereotype.Service;

@Service
public class FetchAllMutationsInProfileUseCase {

  private final MutationRepository mutationRepository;

  public FetchAllMutationsInProfileUseCase(MutationRepository mutationRepository) {
    this.mutationRepository = mutationRepository;
  }

  public List<Mutation> execute(
      MutationMultipleStudyFilter filter, MutationQueryOptions options) {
    if (filter.hasMolecularProfileIds()) {
      return mutationRepository.getMutationsInMultipleMolecularProfiles(
          filter.molecularProfileIds(), null, filter.entrezGeneIds(), options);
    }
    List<String> molecularProfileIds =
        MutationUtil.extractMolecularProfileIds(filter.sampleMolecularIdentifiers());
    List<String> sampleIds = MutationUtil.extractSampleIds(filter.sampleMolecularIdentifiers());
    return mutationRepository.getMutationsInMultipleMolecularProfiles(
        molecularProfileIds, sampleIds, filter.entrezGeneIds(), options);
  }

  public Stream<Mutation> stream(
      MutationMultipleStudyFilter filter, MutationQueryOptions options) {
    if (filter.hasMolecularProfileIds()) {
      return mutationRepository.streamMutationsInMultipleMolecularProfiles(
          filter.molecularProfileIds(), null, filter.entrezGeneIds(), options);
    }
    List<String> molecularProfileIds =
        MutationUtil.extractMolecularProfileIds(filter.sampleMolecularIdentifiers());
    List<String> sampleIds = MutationUtil.extractSampleIds(filter.sampleMolecularIdentifiers());
    return mutationRepository.streamMutationsInMultipleMolecularProfiles(
        molecularProfileIds, sampleIds, filter.entrezGeneIds(), options);
  }
}