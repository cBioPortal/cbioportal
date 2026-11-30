package org.cbioportal.domain.genomic.mutation.util;

import java.util.List;
import org.cbioportal.domain.genomic.mutation.SampleMolecularIdentifier;

public final class MutationUtil {

  private MutationUtil() {}

  public static List<String> extractMolecularProfileIds(
      List<SampleMolecularIdentifier> identifiers) {
    if (identifiers == null || identifiers.isEmpty()) {
      return List.of();
    }
    return identifiers.stream().map(SampleMolecularIdentifier::molecularProfileId).toList();
  }

  public static List<String> extractSampleIds(List<SampleMolecularIdentifier> identifiers) {
    if (identifiers == null || identifiers.isEmpty()) {
      return List.of();
    }
    return identifiers.stream().map(SampleMolecularIdentifier::sampleId).toList();
  }
}
