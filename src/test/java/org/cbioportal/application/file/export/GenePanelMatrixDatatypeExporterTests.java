package org.cbioportal.application.file.export;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;
import org.cbioportal.application.file.export.exporters.ExportDetails;
import org.cbioportal.application.file.export.exporters.GenePanelMatrixDatatypeExporter;
import org.cbioportal.application.file.export.services.GenePanelMatrixService;
import org.cbioportal.application.file.model.GenePanelMatrixItem;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.junit.Test;

public class GenePanelMatrixDatatypeExporterTests {

  @Test
  public void testGenePanelMatrixExportRemovesOnlyLeadingStudyPrefix() {
    var factory = new InMemoryFileWriterFactory();

    GenePanelMatrixItem item = new GenePanelMatrixItem();
    item.setRowKey(1);
    item.setSampleStableId("SAMPLE_1");
    item.setGeneticProfileStableId("demo_demo_mutations");
    item.setGenePanelStableId("PANEL_1");

    GenePanelMatrixService service =
        new GenePanelMatrixService(null) {
          @Override
          public boolean hasGenePanelMatrix(String studyId, Set<String> sampleIds) {
            return true;
          }

          @Override
          public CloseableIterator<GenePanelMatrixItem> getGenePanelMatrix(
              String studyId, Set<String> sampleIds) {
            return new SimpleCloseableIterator<>(List.of(item));
          }

          @Override
          public List<String> getDistinctGeneProfileIdsWithGenePanelMatrix(
              String studyId, Set<String> sampleIds) {
            return List.of("demo_demo_mutations");
          }
        };

    var exporter = new GenePanelMatrixDatatypeExporter(service);

    boolean exported = exporter.exportData(factory, new ExportDetails("demo"));

    assertTrue(exported);

    var fileContents = factory.getFileContents();

    assertEquals(
        Set.of(
            "meta_gene_panel_matrix_gene_panel_matrix.txt",
            "data_gene_panel_matrix_gene_panel_matrix.txt"),
        fileContents.keySet());

    assertEquals(
        """
            SAMPLE_ID\tdemo_mutations
            SAMPLE_1\tPANEL_1
            """,
        fileContents.get("data_gene_panel_matrix_gene_panel_matrix.txt").toString());
  }
}
