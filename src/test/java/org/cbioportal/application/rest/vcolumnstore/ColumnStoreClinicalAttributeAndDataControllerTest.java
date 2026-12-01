package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.response.ClinicalDataDTO;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.repository.ClinicalDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;

class ColumnStoreClinicalAttributeAndDataControllerTest {

  private ClinicalDataRepository clinicalDataRepository;
  private ColumnStoreClinicalAttributeAndDataController controller;

  @BeforeEach
  void setUp() {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    clinicalDataRepository = mock(ClinicalDataRepository.class);
    controller =
        new ColumnStoreClinicalAttributeAndDataController(jdbcClient, clinicalDataRepository);
  }

  @Test
  void getClinicalDataInStudyReturnsClinicalDataDTOs() {
    ClinicalData row =
        ClinicalData.summary(1, "P01_Pri", "P01", "lgg_ucsf_2014", "CANCER_TYPE", "Glioma");
    when(clinicalDataRepository.fetchClinicalDataSummary(
            null, null, List.of("lgg_ucsf_2014"), ClinicalDataType.SAMPLE))
        .thenReturn(List.of(row));

    ResponseEntity<List<ClinicalDataDTO>> resp =
        controller.getClinicalDataInStudy("lgg_ucsf_2014", null, "SAMPLE", 0, 100);

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(1, resp.getBody().size());
    assertEquals("CANCER_TYPE", resp.getBody().get(0).clinicalAttributeId());
    assertEquals("Glioma", resp.getBody().get(0).value());
  }

  @Test
  @SuppressWarnings("unchecked")
  void fetchClinicalDataTableCombinesSampleAndPatientAttributesByUniqueSampleKey() {
    ClinicalData sampleRow =
        ClinicalData.summary(1, "P01_Pri", "P01", "lgg_ucsf_2014", "CANCER_TYPE", "Glioma");
    ClinicalData patientRow = ClinicalData.summary(2, null, "P01", "lgg_ucsf_2014", "AGE", "28");

    when(clinicalDataRepository.fetchClinicalDataSummary(
            null, null, List.of("lgg_ucsf_2014"), ClinicalDataType.SAMPLE))
        .thenReturn(List.of(sampleRow));
    when(clinicalDataRepository.fetchClinicalDataSummary(
            null, null, List.of("lgg_ucsf_2014"), ClinicalDataType.PATIENT))
        .thenReturn(List.of(patientRow));

    var filter =
        new ColumnStoreClinicalAttributeAndDataController.ClinicalDataTableFilter(
            List.of("lgg_ucsf_2014"), null, null);
    ResponseEntity<Map<String, Object>> resp =
        controller.fetchClinicalDataTable(filter, 500, 0, null, "ASC");

    assertEquals(200, resp.getStatusCode().value());
    Map<String, List<ClinicalDataDTO>> byKey =
        (Map<String, List<ClinicalDataDTO>>) resp.getBody().get("byUniqueSampleKey");
    assertEquals(1, byKey.size());
    List<ClinicalDataDTO> attrs = byKey.values().iterator().next();
    assertEquals(2, attrs.size());
    assertTrue(attrs.stream().anyMatch(d -> "CANCER_TYPE".equals(d.clinicalAttributeId())));
    assertTrue(attrs.stream().anyMatch(d -> "AGE".equals(d.clinicalAttributeId())));
  }

  @Test
  void clinicalAttributeJdbcEndpointsWorkWithH2() {
    var ds =
        new org.springframework.jdbc.datasource.DriverManagerDataSource(
            "jdbc:h2:mem:ca_" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    JdbcClient h2 = JdbcClient.create(ds);
    h2.sql("CREATE ALIAS IF NOT EXISTS toString FOR \"java.lang.String.valueOf(int)\"").update();
    h2.sql("CREATE TABLE cancer_study (cancer_study_id INT, cancer_study_identifier VARCHAR(64))")
        .update();
    h2.sql("INSERT INTO cancer_study VALUES (1, 'lgg_ucsf_2014')").update();
    h2.sql(
            """
            CREATE TABLE clinical_attribute_meta (
              cancer_study_id INT,
              attr_id VARCHAR(64),
              display_name VARCHAR(128),
              description VARCHAR(256),
              datatype VARCHAR(32),
              patient_attribute BOOLEAN,
              priority INT
            )
            """)
        .update();
    h2.sql(
            "INSERT INTO clinical_attribute_meta VALUES (1, 'AGE', 'Diagnosis Age', 'Age', 'NUMBER', true, 1)")
        .update();

    var h2Controller =
        new ColumnStoreClinicalAttributeAndDataController(h2, clinicalDataRepository);
    assertEquals(1, h2Controller.getAllClinicalAttributes(null).getBody().size());
    assertEquals(1, h2Controller.getClinicalAttributesByStudy("lgg_ucsf_2014").getBody().size());
    assertEquals(
        1, h2Controller.fetchClinicalAttributes(List.of("lgg_ucsf_2014")).getBody().size());
    assertEquals(1, h2Controller.fetchClinicalAttributes(List.of()).getBody().size());
    assertEquals(
        200,
        h2Controller
            .getClinicalAttributeByStudyAndId("lgg_ucsf_2014", "AGE")
            .getStatusCode()
            .value());
    assertEquals(
        404,
        h2Controller
            .getClinicalAttributeByStudyAndId("lgg_ucsf_2014", "MISSING")
            .getStatusCode()
            .value());
  }
}
