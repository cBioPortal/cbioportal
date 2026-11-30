package org.cbioportal.domain.genomic.mutation;

import java.io.Serializable;
import java.util.List;

public record MutationMultipleStudyFilter(
    List<SampleMolecularIdentifier> sampleMolecularIdentifiers,
    List<String> molecularProfileIds,
    List<Integer> entrezGeneIds)
    implements Serializable {

  public boolean hasMolecularProfileIds() {
    return molecularProfileIds != null && !molecularProfileIds.isEmpty();
  }
}
