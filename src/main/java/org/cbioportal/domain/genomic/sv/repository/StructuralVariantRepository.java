package org.cbioportal.domain.genomic.sv.repository;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.sv.StructuralVariant;

public interface StructuralVariantRepository {

  List<StructuralVariant> fetchStructuralVariants(
      Collection<String> molecularProfileIds,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds);

  Stream<StructuralVariant> streamStructuralVariants(
      Collection<String> molecularProfileIds,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds);
}
