package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalEvent;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.cbioportal.domain.clinical.repository.ClinicalEventRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ColumnStoreRemainingLegacyControllerTest {

  private ColumnStoreRemainingLegacyController controller;

  @BeforeEach
  void setUp() {
    DriverManagerDataSource ds =
        new DriverManagerDataSource(
            "jdbc:h2:mem:rem_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    JdbcClient jdbcClient = JdbcClient.create(ds);

    jdbcClient
        .sql("CREATE TABLE cancer_study (cancer_study_id INT, cancer_study_identifier VARCHAR(64))")
        .update();
    jdbcClient.sql("INSERT INTO cancer_study VALUES (1, 'lgg_ucsf_2014')").update();

    jdbcClient
        .sql("CREATE TABLE patient (internal_id INT, cancer_study_id INT, stable_id VARCHAR(64))")
        .update();
    jdbcClient.sql("INSERT INTO patient VALUES (100, 1, 'P01')").update();

    jdbcClient
        .sql(
            "CREATE TABLE mutsig (cancer_study_id INT, entrez_gene_id INT, rank INT, num_mutated_cases INT, p_value DOUBLE, q_value DOUBLE)")
        .update();
    jdbcClient.sql("INSERT INTO mutsig VALUES (1, 3417, 1, 20, 0.001, 0.01)").update();

    ClinicalDataRepository clinicalDataRepository = mock(ClinicalDataRepository.class);
    when(clinicalDataRepository.fetchClinicalDataSummary(any(), any(), any(), any()))
        .thenReturn(
            List.of(ClinicalData.summary(1, "P01_Pri", "P01", "lgg_ucsf_2014", "AGE", "28")));

    ClinicalEventRepository clinicalEventRepository = mock(ClinicalEventRepository.class);
    when(clinicalEventRepository.getPatientClinicalEvents(
            any(),
            any(),
            any(),
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt(),
            any(),
            any()))
        .thenReturn(
            List.of(ClinicalEvent.summary(1, "Specimen", "P01", "lgg_ucsf_2014", 124, null)));

    controller =
        new ColumnStoreRemainingLegacyController(
            jdbcClient, clinicalDataRepository, clinicalEventRepository);
  }

  @Test
  void healthPatientsAndClinicalDataEndpointsWork() {
    assertEquals(200, controller.health().getStatusCode().value());
    assertEquals(1, controller.getAllPatientsSimple(0, 100).getBody().size());
    assertEquals(1, controller.getPatientsByStudy("lgg_ucsf_2014").getBody().size());
    assertEquals(200, controller.getPatientById("lgg_ucsf_2014", "P01").getStatusCode().value());
    assertEquals(404, controller.getPatientById("lgg_ucsf_2014", "NOPE").getStatusCode().value());

    assertTrue(controller.fetchPatients(null).getBody().isEmpty());
    assertEquals(
        1,
        controller
            .fetchPatients(
                new ColumnStoreRemainingLegacyController.PatientFilter(
                    null, List.of("lgg_ucsf_2014")))
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .fetchPatients(
                new ColumnStoreRemainingLegacyController.PatientFilter(
                    List.of(
                        new ColumnStoreRemainingLegacyController.PatientIdentifier(
                            "P01", "lgg_ucsf_2014")),
                    null))
            .getBody()
            .size());

    assertEquals(
        1,
        controller
            .getPatientClinicalData("lgg_ucsf_2014", "P01", ProjectionType.SUMMARY)
            .getBody()
            .size());
    assertEquals(
        200,
        controller
            .getPatientClinicalData("lgg_ucsf_2014", "P01", ProjectionType.DETAILED)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .getPatientClinicalData("lgg_ucsf_2014", "P01", ProjectionType.ID)
            .getStatusCode()
            .value());
    assertEquals(
        1,
        controller
            .getSampleClinicalData("lgg_ucsf_2014", "P01_Pri", ProjectionType.SUMMARY)
            .getBody()
            .size());
    assertEquals(
        200,
        controller
            .getSampleClinicalData("lgg_ucsf_2014", "P01_Pri", ProjectionType.DETAILED)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .getSampleClinicalData("lgg_ucsf_2014", "P01_Pri", ProjectionType.ID)
            .getStatusCode()
            .value());
    assertEquals(
        1,
        controller
            .getPatientClinicalEvents(
                "lgg_ucsf_2014", "P01", ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getBody()
            .size());
    var smg =
        controller
            .getSignificantlyMutatedGenes(
                "lgg_ucsf_2014", ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getBody();
    assertEquals(1, smg.size());
    assertEquals(3417, smg.get(0).get("entrezGeneId"));
  }
}
