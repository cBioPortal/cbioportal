package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ColumnStorePatientSampleAndSampleListControllerTest {

  private ColumnStorePatientSampleAndSampleListController controller;

  @BeforeEach
  void setUp() {
    DriverManagerDataSource ds =
        new DriverManagerDataSource(
            "jdbc:h2:mem:sl_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    JdbcClient jdbcClient = JdbcClient.create(ds);

    jdbcClient
        .sql("CREATE TABLE cancer_study (cancer_study_id INT, cancer_study_identifier VARCHAR(64))")
        .update();
    jdbcClient.sql("INSERT INTO cancer_study VALUES (1, 'lgg_ucsf_2014')").update();

    jdbcClient
        .sql(
            """
            CREATE TABLE sample_list (
              list_id INT,
              cancer_study_id INT,
              stable_id VARCHAR(64),
              name VARCHAR(128),
              description VARCHAR(256),
              category VARCHAR(64)
            )
            """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO sample_list VALUES (10, 1, 'lgg_ucsf_2014_all', 'All Samples', 'Desc', 'all_cases_in_study')")
        .update();

    jdbcClient.sql("CREATE TABLE sample (internal_id INT, stable_id VARCHAR(64))").update();
    jdbcClient.sql("INSERT INTO sample VALUES (200, 'P01_Pri')").update();

    jdbcClient.sql("CREATE TABLE sample_list_list (list_id INT, sample_id INT)").update();
    jdbcClient.sql("INSERT INTO sample_list_list VALUES (10, 200)").update();

    jdbcClient
        .sql("CREATE TABLE cancer_study_tags (cancer_study_id INT, tags VARCHAR(256))")
        .update();
    jdbcClient.sql("INSERT INTO cancer_study_tags VALUES (1, '{\"a\":1}')").update();

    controller = new ColumnStorePatientSampleAndSampleListController(jdbcClient);
  }

  @Test
  void sampleListAndStudyTagEndpointsWork() {
    assertEquals(1, controller.getAllSampleLists(null).getBody().size());
    assertEquals(1, controller.getAllSampleListsInStudy("lgg_ucsf_2014").getBody().size());
    assertEquals(1, controller.fetchSampleLists(List.of("lgg_ucsf_2014_all")).getBody().size());
    assertEquals(1, controller.fetchSampleLists(List.of()).getBody().size());
    assertEquals(200, controller.getSampleList("lgg_ucsf_2014_all").getStatusCode().value());
    assertEquals(404, controller.getSampleList("missing").getStatusCode().value());
    assertEquals(
        List.of("P01_Pri"), controller.getAllSampleIdsInSampleList("lgg_ucsf_2014_all").getBody());
    assertEquals(200, controller.getTagsInStudy("lgg_ucsf_2014").getStatusCode().value());
    assertTrue(controller.getTagsInStudy("missing").getBody() instanceof java.util.Map);
  }
}
