package org.cbioportal.domain.gene.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.GenePanel;
import org.cbioportal.domain.gene.GenePanelData;
import org.cbioportal.domain.gene.GenePanelMatrixItem;

public interface GenePanelRepository {

  List<GenePanel> getAllGenePanels(
      ProjectionType projection, int pageSize, int pageNumber, String sortBy, String direction);

  CountMeta getMetaGenePanels();

  Optional<GenePanel> getGenePanel(String genePanelId, ProjectionType projection);

  List<GenePanel> fetchGenePanels(Collection<String> genePanelIds, ProjectionType projection);

  List<GenePanelData> getGenePanelDataBySampleListId(
      String molecularProfileId, String sampleListId);

  List<GenePanelData> getGenePanelDataBySampleIds(
      String molecularProfileId, Collection<String> sampleIds);

  Stream<GenePanelData> streamGenePanelDataByMolecularProfileIds(
      Collection<String> molecularProfileIds);

  boolean hasGenePanelMatrix(String studyId, Collection<String> sampleIds);

  Stream<GenePanelMatrixItem> streamGenePanelMatrix(String studyId, Collection<String> sampleIds);

  List<String> getDistinctGeneProfileIdsWithGenePanelMatrix(
      String studyId, Collection<String> sampleIds);
}
