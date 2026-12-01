package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.cbioportal.domain.assay.GenericAssayMetaFilter;
import org.cbioportal.domain.assay.usecase.GetGenericAssayMetaUseCase;
import org.cbioportal.domain.common.ProjectionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

class ColumnStoreGenericAssayControllerTest {

  private GetGenericAssayMetaUseCase metaUseCase;
  private ColumnStoreGenericAssayController controller;

  @BeforeEach
  void setUp() {
    metaUseCase = mock(GetGenericAssayMetaUseCase.class);
    JdbcClient jdbcClient = mock(JdbcClient.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
    when(jdbcClient
            .sql(any())
            .params(any(java.util.Map.class))
            .query(any(org.springframework.jdbc.core.RowMapper.class))
            .list())
        .thenReturn(List.of(java.util.Map.of("molecularProfileId", "mp1")));
    controller = new ColumnStoreGenericAssayController(metaUseCase, new ObjectMapper(), jdbcClient);
  }

  @Test
  void fetchGenericAssayMetaRejectsMismatchedPaginationParams() {
    GenericAssayMetaFilter filter = new GenericAssayMetaFilter(List.of("mp1"), List.of("ga1"));
    assertThrows(
        ResponseStatusException.class,
        () -> controller.fetchGenericAssayMeta(filter, null, 10, null, ProjectionType.SUMMARY));
  }

  @Test
  void fetchGenericAssayMetaWithPaginationSetsTotalCountHeader() {
    GenericAssayMetaFilter filter = new GenericAssayMetaFilter(List.of("mp1"), List.of("ga1"));
    when(metaUseCase.count(any(), any(), any(), any())).thenReturn(5);
    when(metaUseCase.execute(any(), any(), any(), any(), any(), any())).thenReturn(List.of());

    ResponseEntity<StreamingResponseBody> resp =
        controller.fetchGenericAssayMeta(filter, null, 10, 0, ProjectionType.SUMMARY);

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(
        "5",
        resp.getHeaders()
            .getFirst(
                org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil
                    .TOTAL_COUNT_HEADER));
  }

  @Test
  void getGenericAssayMetaByProfileAndStableIdReturn200() {
    when(metaUseCase.execute(any(), any(), any())).thenReturn(List.of());

    assertEquals(
        200, controller.getGenericAssayMeta("mp1", ProjectionType.SUMMARY).getStatusCode().value());
    assertEquals(
        200,
        controller
            .getGenericAssayMetaByStableId("ga1", ProjectionType.SUMMARY)
            .getStatusCode()
            .value());
  }

  @Test
  void fetchGenericAssayDataMultipleReturnsEmptyWhenNullOrEmpty() {
    assertEquals(
        0, controller.fetchGenericAssayDataMultiple(null, ProjectionType.SUMMARY).getBody().size());
    assertEquals(
        0,
        controller
            .fetchGenericAssayDataMultiple(
                new ColumnStoreGenericAssayController.GenericAssayDataFilter(
                    null, null, null, List.of()),
                ProjectionType.SUMMARY)
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .getGenericAssayDataByStableId("mp1", "ga1", "sl1", ProjectionType.SUMMARY)
            .getBody()
            .size());
    assertEquals(
        1,
        controller
            .fetchGenericAssayDataMultiple(
                new ColumnStoreGenericAssayController.GenericAssayDataFilter(
                    null, null, List.of("ga1"), List.of("mp1")),
                ProjectionType.SUMMARY)
            .getBody()
            .size());
  }
}
