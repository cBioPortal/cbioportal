package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataMultiStudyFilter;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataMetaUseCase;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataUseCase;
import org.cbioportal.domain.common.ProjectionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

class ColumnStoreClinicalDataControllerTest {

  private FetchClinicalDataMetaUseCase metaUseCase;
  private FetchClinicalDataUseCase fetchUseCase;
  private ColumnStoreClinicalDataController controller;

  @BeforeEach
  void setUp() {
    metaUseCase = mock(FetchClinicalDataMetaUseCase.class);
    fetchUseCase = mock(FetchClinicalDataUseCase.class);
    controller =
        new ColumnStoreClinicalDataController(metaUseCase, fetchUseCase, new ObjectMapper());
  }

  @Test
  void fetchClinicalDataMetaReturnsTotalCountHeader() {
    ClinicalDataMultiStudyFilter filter = mock(ClinicalDataMultiStudyFilter.class);
    when(metaUseCase.execute(filter, ClinicalDataType.PATIENT)).thenReturn(42);

    ResponseEntity<StreamingResponseBody> resp =
        controller.fetchClinicalData(ClinicalDataType.PATIENT, filter, ProjectionType.META);

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(
        "42",
        resp.getHeaders()
            .getFirst(
                org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil
                    .TOTAL_COUNT_HEADER));
  }

  @Test
  void fetchClinicalDataStreamsJsonArray() throws Exception {
    ClinicalDataMultiStudyFilter filter = mock(ClinicalDataMultiStudyFilter.class);
    ClinicalData row =
        ClinicalData.summary(1, "P01_Pri", "P01", "lgg_ucsf_2014", "CANCER_TYPE", "Glioma");
    when(fetchUseCase.stream(eq(filter), eq(ClinicalDataType.SAMPLE), eq(ProjectionType.SUMMARY)))
        .thenReturn(Stream.of(row));

    ResponseEntity<StreamingResponseBody> resp =
        controller.fetchClinicalData(ClinicalDataType.SAMPLE, filter, ProjectionType.SUMMARY);

    assertEquals(200, resp.getStatusCode().value());
    assertNotNull(resp.getBody());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    resp.getBody().writeTo(out);
    String json = out.toString();
    assertEquals(true, json.contains("CANCER_TYPE"));
    assertEquals(true, json.contains("Glioma"));
  }
}
