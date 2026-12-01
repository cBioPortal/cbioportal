package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.GenePanelData;
import org.cbioportal.domain.gene.repository.GenePanelRepository;
import org.cbioportal.domain.gene.repository.GeneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ColumnStoreGeneControllerTest {

  private JdbcClient jdbcClient;
  private GeneRepository geneRepository;
  private GenePanelRepository genePanelRepository;
  private ColumnStoreGeneController controller;

  @BeforeEach
  void setUp() {
    DriverManagerDataSource ds =
        new DriverManagerDataSource(
            "jdbc:h2:mem:gene_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    jdbcClient = JdbcClient.create(ds);

    jdbcClient
        .sql(
            """
            CREATE TABLE gene (
              entrez_gene_id INT,
              hugo_gene_symbol VARCHAR(64),
              type VARCHAR(64),
              genetic_entity_id INT,
              cytoband VARCHAR(32),
              length INT
            )
            """)
        .update();
    jdbcClient
        .sql("INSERT INTO gene VALUES (3417, 'IDH1', 'protein-coding', 1, '2q34', 1000)")
        .update();

    jdbcClient
        .sql("CREATE TABLE gene_panel (gene_panel_id VARCHAR(64), description VARCHAR(256))")
        .update();
    jdbcClient.sql("INSERT INTO gene_panel VALUES ('IMPACT468', 'MSK-IMPACT 468')").update();

    jdbcClient
        .sql(
            "CREATE ALIAS IF NOT EXISTS toString AS 'String toString(long x) { return Long.toString(x); }'")
        .update();
    jdbcClient
        .sql(
            "CREATE TABLE geneset (id INT, name VARCHAR(128), desc_text VARCHAR(256), ref_link VARCHAR(256))")
        .update();
    jdbcClient
        .sql("INSERT INTO geneset VALUES (1, 'HALLMARK_P53', 'P53 pathway', 'http://ref')")
        .update();

    jdbcClient.sql("CREATE TABLE geneset_version (version VARCHAR(64))").update();
    jdbcClient.sql("INSERT INTO geneset_version VALUES ('v7.5')").update();
    jdbcClient
        .sql(
            "CREATE TABLE geneset_hierarchy_node (node_id INT, node_name VARCHAR(64), parent_id INT)")
        .update();
    jdbcClient.sql("INSERT INTO geneset_hierarchy_node VALUES (1, 'Root', NULL)").update();

    geneRepository = mock(GeneRepository.class);
    genePanelRepository = mock(GenePanelRepository.class);
    controller = new ColumnStoreGeneController(jdbcClient, geneRepository, genePanelRepository);
  }

  @Test
  void geneEndpointsWorkForJdbcAndRepositoryPaths() {
    assertEquals(1, controller.getAllGenes(null, "SUMMARY", 0, 100).getBody().size());
    assertEquals(1, controller.getAllGenes("IDH", "SUMMARY", 0, 100).getBody().size());
    assertEquals(1, controller.fetchGenes(List.of("IDH1"), "HUGO_GENE_SYMBOL").getBody().size());
    assertEquals(1, controller.fetchGenes(List.of("3417"), "ENTREZ_GENE_ID").getBody().size());
    assertTrue(controller.fetchGenes(List.of(), "HUGO_GENE_SYMBOL").getBody().isEmpty());

    Gene idh1 = new Gene(3417, "IDH1", "protein-coding");
    when(geneRepository.getGeneByEntrezGeneId(3417)).thenReturn(Optional.of(idh1));
    when(geneRepository.getGenesByHugoGeneSymbol("IDH1")).thenReturn(List.of(idh1));
    when(geneRepository.getGenesByHugoGeneSymbol("MISSING")).thenReturn(List.of());
    when(geneRepository.getAliasesOfGeneByEntrezGeneId(3417)).thenReturn(List.of("PICD"));
    when(geneRepository.getAliasesOfGeneByHugoGeneSymbol("IDH1")).thenReturn(List.of("PICD"));

    assertEquals("IDH1", controller.getGene("3417").getBody().hugoGeneSymbol());
    assertEquals("IDH1", controller.getGene("IDH1").getBody().hugoGeneSymbol());
    assertEquals(404, controller.getGene("MISSING").getStatusCode().value());
    assertEquals(List.of("PICD"), controller.getAliasesOfGene("3417").getBody());
    assertEquals(List.of("PICD"), controller.getAliasesOfGene("IDH1").getBody());
  }

  @Test
  void genePanelAndGenesetEndpointsWork() {
    when(genePanelRepository.getAllGenePanels(any(), anyInt(), anyInt(), any(), any()))
        .thenReturn(List.of());
    assertEquals(
        200,
        controller
            .getAllGenePanels(ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getStatusCode()
            .value());

    assertEquals(1, controller.fetchGenePanels(List.of("IMPACT468")).getBody().size());
    assertTrue(controller.fetchGenePanels(List.of()).getBody().isEmpty());
    assertEquals("IMPACT468", controller.getGenePanel("IMPACT468").getBody().genePanelId());
    assertEquals(404, controller.getGenePanel("NOPE").getStatusCode().value());

    GenePanelData gpd = mock(GenePanelData.class);
    when(genePanelRepository.streamGenePanelDataByMolecularProfileIds(any()))
        .thenReturn(Stream.of(gpd));
    when(genePanelRepository.getGenePanelDataBySampleIds(any(), any())).thenReturn(List.of(gpd));
    when(genePanelRepository.getGenePanelDataBySampleListId(any(), any())).thenReturn(List.of(gpd));

    assertTrue(controller.fetchGenePanelData(null).getBody().isEmpty());
    assertEquals(
        1,
        controller
            .fetchGenePanelData(
                new ColumnStoreGeneController.GenePanelDataMultipleStudyFilter(
                    null, List.of("mp1")))
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .fetchGenePanelData(
                new ColumnStoreGeneController.GenePanelDataMultipleStudyFilter(
                    List.of(
                        new ColumnStoreGeneController.SampleMolecularIdentifierGroup(
                            "mp1", List.of("s1"))),
                    null))
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .fetchGenePanelDataInProfile(
                "mp1", new ColumnStoreGeneController.GenePanelDataFilter("sl1", null))
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .fetchGenePanelDataInProfile(
                "mp1", new ColumnStoreGeneController.GenePanelDataFilter(null, List.of("s1")))
            .getBody()
            .size());
    assertTrue(controller.fetchGenePanelDataInProfile("mp1", null).getBody().isEmpty());

    assertEquals(1, controller.getAllGenesets(null, "SUMMARY").getBody().size());
    var genesetById = controller.getGeneset("1");
    assertEquals(200, genesetById.getStatusCode().value());
    assertEquals("HALLMARK_P53", genesetById.getBody().name());
    assertEquals("P53 pathway", genesetById.getBody().description());
    assertEquals(200, controller.getGeneset("HALLMARK_P53").getStatusCode().value());
    assertEquals(404, controller.getGeneset("MISSING_GENESET").getStatusCode().value());
    assertEquals(1, controller.fetchGenesets(List.of("HALLMARK_P53")).getBody().size());
    assertTrue(controller.fetchGenesets(List.of()).getBody().isEmpty());
    assertEquals(200, controller.getGenesetVersions().getStatusCode().value());
    assertEquals(200, controller.getGenesetHierarchy().getStatusCode().value());
  }
}
