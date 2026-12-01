package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;

class ColumnStoreTreatmentControllerTest {

  private ColumnStoreTreatmentController controller;

  @BeforeEach
  void setUp() {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    controller = new ColumnStoreTreatmentController(jdbcClient);
  }

  @Test
  void displayTreatmentsReturnsFalseForEmptyOrNullStudyIds() {
    ResponseEntity<Boolean> pNull = controller.displayPatientTreatments(null);
    ResponseEntity<Boolean> pEmpty = controller.displayPatientTreatments(List.of());
    ResponseEntity<Boolean> sNull = controller.displaySampleTreatments(null);
    ResponseEntity<Boolean> sEmpty = controller.displaySampleTreatments(List.of());

    assertEquals(200, pNull.getStatusCode().value());
    assertFalse(pNull.getBody());
    assertFalse(pEmpty.getBody());
    assertFalse(sNull.getBody());
    assertFalse(sEmpty.getBody());
  }

  @Test
  void fetchPatientAndSampleTreatmentsWorkWithH2() {
    var ds =
        new org.springframework.jdbc.datasource.DriverManagerDataSource(
            "jdbc:h2:mem:tr_" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;NON_KEYWORDS=KEY",
            "sa",
            "");
    JdbcClient h2 = JdbcClient.create(ds);
    h2.sql(
            """
            CREATE TABLE treatment (
              study_id VARCHAR(64),
              patient_id VARCHAR(64),
              sample_id VARCHAR(64),
              treatment_type VARCHAR(64),
              agent VARCHAR(64),
              start_date VARCHAR(32),
              end_date VARCHAR(32)
            )
            """)
        .update();
    h2.sql(
            "INSERT INTO treatment VALUES ('lgg_ucsf_2014', 'P01', 'P01_Pri', 'Chemo', 'TMZ', '0', '100')")
        .update();

    var h2Controller = new ColumnStoreTreatmentController(h2);
    assertEquals(1, h2Controller.fetchPatientTreatments(null).getBody().size());
    assertEquals(1, h2Controller.fetchSampleTreatments(null).getBody().size());

    h2.sql(
            "CREATE TABLE clinical_event_data_derived (cancer_study_identifier VARCHAR(64), event_type VARCHAR(64), key VARCHAR(64))")
        .update();
    assertEquals(
        200,
        h2Controller.displayPatientTreatments(List.of("lgg_ucsf_2014")).getStatusCode().value());
  }
}
