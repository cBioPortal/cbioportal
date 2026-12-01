package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.cna.CopyNumberSegment;
import org.cbioportal.domain.genomic.cna.repository.CnaRepository;
import org.cbioportal.domain.studyview.ClinicalDataBinCountFilter;
import org.cbioportal.domain.studyview.ClinicalDataBinFilter;
import org.cbioportal.domain.studyview.StudyViewFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ColumnStorePortalMetadataControllerTest {

  private JdbcClient jdbcClient;
  private CnaRepository cnaRepository;
  private ColumnStorePortalMetadataController controller;

  @BeforeEach
  void setUp() {
    DriverManagerDataSource ds =
        new DriverManagerDataSource(
            "jdbc:h2:mem:pm_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;NON_KEYWORDS=END",
            "sa",
            "");
    jdbcClient = JdbcClient.create(ds);

    jdbcClient
        .sql(
            """
            CREATE TABLE type_of_cancer (
              type_of_cancer_id VARCHAR(64),
              name VARCHAR(128),
              dedicated_color VARCHAR(64),
              short_name VARCHAR(64),
              parent VARCHAR(64)
            )
            """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO type_of_cancer VALUES ('difg', 'Diffuse Glioma', 'Blue', 'DIFG', 'brain')")
        .update();

    jdbcClient.sql("CREATE TABLE info (db_schema_version VARCHAR(32))").update();
    jdbcClient.sql("INSERT INTO info VALUES ('2.13.0')").update();

    jdbcClient
        .sql("CREATE TABLE cancer_study (cancer_study_id INT, cancer_study_identifier VARCHAR(64))")
        .update();
    jdbcClient.sql("INSERT INTO cancer_study VALUES (1, 'lgg_ucsf_2014')").update();

    jdbcClient
        .sql(
            """
            CREATE TABLE resource_definition (
              resource_id VARCHAR(64),
              cancer_study_id INT,
              display_name VARCHAR(128),
              description VARCHAR(256),
              resource_type VARCHAR(64),
              open_by_default BOOLEAN,
              priority INT,
              custom_metadata VARCHAR(256)
            )
            """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO resource_definition VALUES ('r1', 1, 'Res 1', 'Desc', 'SAMPLE', true, 1, '{}')")
        .update();

    jdbcClient
        .sql(
            "CREATE TABLE genetic_profile (genetic_profile_id INT, cancer_study_id INT, stable_id VARCHAR(64))")
        .update();
    jdbcClient
        .sql("INSERT INTO genetic_profile VALUES (10, 1, 'lgg_ucsf_2014_mutations')")
        .update();

    jdbcClient
        .sql(
            """
            CREATE TABLE alteration_driver_annotation (
              genetic_profile_id INT,
              driver_filter VARCHAR(64),
              driver_filter_annotation VARCHAR(64),
              driver_tiers_filter VARCHAR(64),
              driver_tiers_filter_annotation VARCHAR(64)
            )
            """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO alteration_driver_annotation VALUES (10, 'Putative_Driver', 'A', 'T1', 'B')")
        .update();

    jdbcClient
        .sql(
            """
            CREATE TABLE clinical_data_derived (
              cancer_study_identifier VARCHAR(64),
              attribute_name VARCHAR(64),
              attribute_value VARCHAR(64)
            )
            """)
        .update();
    jdbcClient
        .sql("INSERT INTO clinical_data_derived VALUES ('lgg_ucsf_2014', 'AGE', '28')")
        .update();
    jdbcClient
        .sql("INSERT INTO clinical_data_derived VALUES ('lgg_ucsf_2014', 'AGE', '42')")
        .update();

    jdbcClient
        .sql("CREATE TABLE cancer_study_tags (cancer_study_id INT, tags VARCHAR(256))")
        .update();
    jdbcClient.sql("INSERT INTO cancer_study_tags VALUES (1, '{\"k\":\"v\"}')").update();

    jdbcClient
        .sql(
            """
            CREATE TABLE copy_number_segment (
              study_id VARCHAR(64),
              patient_id VARCHAR(64),
              sample_id VARCHAR(64),
              chromosome VARCHAR(16),
              start BIGINT,
              end BIGINT,
              segment_mean DOUBLE,
              number_of_probes INT
            )
            """)
        .update();
    jdbcClient
        .sql(
            "INSERT INTO copy_number_segment VALUES ('lgg_ucsf_2014', 'P01', 'P01_Pri', '1', 100, 200, 0.5, 10)")
        .update();

    cnaRepository = mock(CnaRepository.class);
    when(cnaRepository.streamCopyNumberSegments(any(), any(), anyInt(), anyInt(), any(), any()))
        .thenReturn(
            Stream.of(
                new CopyNumberSegment(
                    "s1",
                    1,
                    "p1",
                    1,
                    "lgg_ucsf_2014",
                    "P01_Pri",
                    "P01",
                    "uk1",
                    "1",
                    100L,
                    200L,
                    10,
                    0.5)));

    controller =
        new ColumnStorePortalMetadataController(
            jdbcClient,
            cnaRepository,
            "7.2.6",
            "main",
            "abc123",
            "abc",
            "v7.2.6",
            "v7.2.6",
            "msg",
            "msg",
            "u@e.com",
            "user",
            false);
  }

  @Test
  void cancerTypesInfoAndVirtualStudiesWork() {
    var all = controller.getAllCancerTypes("SUMMARY");
    assertEquals(1, all.getBody().size());
    assertEquals("difg", all.getBody().get(0).cancerTypeId());

    var one = controller.getCancerType("difg");
    assertEquals(200, one.getStatusCode().value());
    assertEquals(404, controller.getCancerType("missing").getStatusCode().value());

    var info = controller.getInfo();
    assertEquals(200, info.getStatusCode().value());

    assertTrue(controller.getPublicVirtualStudies().getBody().isEmpty());
  }

  @Test
  void resourceDefinitionsDriverAnnotationsAndTagsWork() {
    assertEquals(1, controller.getAllResourceDefinitions().getBody().size());
    assertEquals(1, controller.fetchResourceDefinitions(List.of("lgg_ucsf_2014")).getBody().size());
    assertTrue(controller.fetchResourceDefinitions(List.of()).getBody().isEmpty());

    assertEquals(
        1, controller.fetchCustomDriverAnnotationReport(List.of("lgg_ucsf_2014")).getBody().size());
    assertTrue(controller.fetchCustomDriverAnnotationReport(List.of()).getBody().isEmpty());

    assertEquals(1, controller.fetchStudyTags(List.of("lgg_ucsf_2014")).getBody().size());
    assertTrue(controller.fetchStudyTags(List.of()).getBody().isEmpty());
  }

  @Test
  void clinicalAttributeCountsAndCopyNumberSegmentsWork() {
    var counts =
        controller.fetchClinicalAttributeCounts(
            new ColumnStorePortalMetadataController.ClinicalAttributeCountFilter(
                List.of("lgg_ucsf_2014")));
    assertEquals(1, counts.getBody().size());
    assertEquals("AGE", counts.getBody().get(0).get("clinicalAttributeId"));
    assertEquals(2L, counts.getBody().get(0).get("count"));
    assertTrue(controller.fetchClinicalAttributeCounts(null).getBody().isEmpty());

    var segs =
        controller.getCopyNumberSegmentsInSample(
            "lgg_ucsf_2014", "P01_Pri", "1", 100, 0, null, "ASC");
    assertEquals(1, segs.getBody().size());
    assertFalse(controller.fetchCopyNumberSegments(null).getBody() == null);

    // Empty/null bin counts
    assertTrue(controller.fetchClinicalDataBinCounts(null, "STATIC").getBody().isEmpty());
    StudyViewFilter svf = mock(StudyViewFilter.class);
    when(svf.studyIds()).thenReturn(List.of("lgg_ucsf_2014"));
    var emptyFilter = new ClinicalDataBinCountFilter(List.of(), svf);
    assertTrue(controller.fetchClinicalDataBinCounts(emptyFilter, "STATIC").getBody().isEmpty());
  }

  @Test
  void fetchClinicalDataBinCountsComputesTukeyFencesAndTailBins() {
    JdbcClient mockJdbc = mock(JdbcClient.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
    // Stats: min=20, max=100, q1=25, q3=45, cnt=20 -> upperFence=75 (< max=100, so
    // hasUpperTail=true)
    when(mockJdbc
            .sql(org.mockito.ArgumentMatchers.contains("quantileExact"))
            .param(any(), any())
            .param(any(), any())
            .query(any(org.springframework.jdbc.core.RowMapper.class))
            .single())
        .thenReturn(new double[] {20.0, 100.0, 25.0, 45.0, 20.0});
    when(mockJdbc
            .sql(org.mockito.ArgumentMatchers.contains("multiIf"))
            .param(any(), any())
            .param(any(), any())
            .param(any(), any())
            .param(any(), any())
            .param(any(), any())
            .param(any(), any())
            .param(any(), any())
            .query(any(org.springframework.jdbc.core.RowMapper.class))
            .list())
        .thenReturn(List.of());

    var binController =
        new ColumnStorePortalMetadataController(
            mockJdbc, cnaRepository, "7.2.6", "m", "a", "a", "v", "v", "m", "m", "e", "u", false);
    StudyViewFilter svf = mock(StudyViewFilter.class);
    when(svf.studyIds()).thenReturn(List.of("lgg_ucsf_2014"));
    var attr = new ClinicalDataBinFilter("AGE", false, null, null, null, null, null);
    var resp =
        binController.fetchClinicalDataBinCounts(
            new ClinicalDataBinCountFilter(List.of(attr), svf), "STATIC");
    assertEquals(200, resp.getStatusCode().value());
    assertFalse(resp.getBody().isEmpty());
    assertTrue(resp.getBody().stream().anyMatch(b -> ">".equals(b.get("specialValue"))));

    // Also cover zero-count & flat-range branches + lower tail bin
    when(mockJdbc
            .sql(org.mockito.ArgumentMatchers.contains("quantileExact"))
            .param(any(), any())
            .param(any(), any())
            .query(any(org.springframework.jdbc.core.RowMapper.class))
            .single())
        .thenReturn(new double[] {0.0, 0.0, 0.0, 0.0, 0.0});
    assertTrue(
        binController
            .fetchClinicalDataBinCounts(
                new ClinicalDataBinCountFilter(List.of(attr), svf), "STATIC")
            .getBody()
            .isEmpty());
    // Cover fetchCopyNumberSegments
    assertEquals(200, controller.fetchCopyNumberSegments(null).getStatusCode().value());
  }
}
