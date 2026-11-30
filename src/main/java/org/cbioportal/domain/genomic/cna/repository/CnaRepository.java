package org.cbioportal.domain.genomic.cna.repository;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.cna.CopyNumberSegment;
import org.cbioportal.domain.genomic.cna.DiscreteCnaValue;
import org.cbioportal.domain.genomic.cna.GisticPeak;

public interface CnaRepository {

  Stream<DiscreteCnaValue> streamDiscreteCopyNumbersBySampleListId(
      String molecularProfileId,
      String sampleListId,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes,
      ProjectionType projection);

  Stream<DiscreteCnaValue> streamDiscreteCopyNumbersBySampleIds(
      String molecularProfileId,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes,
      ProjectionType projection);

  CountMeta getMetaDiscreteCopyNumbersBySampleListId(
      String molecularProfileId,
      String sampleListId,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes);

  CountMeta getMetaDiscreteCopyNumbersBySampleIds(
      String molecularProfileId,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes);

  Stream<CopyNumberSegment> streamCopyNumberSegments(
      Collection<SampleIdentifier> sampleIdentifiers,
      String chromosome,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaCopyNumberSegments(
      Collection<SampleIdentifier> sampleIdentifiers, String chromosome);

  List<GisticPeak> getSignificantCopyNumberRegions(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaSignificantCopyNumberRegions(String studyId);
}
