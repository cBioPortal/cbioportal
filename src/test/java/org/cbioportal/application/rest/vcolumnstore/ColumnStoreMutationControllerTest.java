package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.mutation.Mutation;
import org.cbioportal.domain.genomic.mutation.MutationMeta;
import org.cbioportal.domain.genomic.mutation.MutationMultipleStudyFilter;
import org.cbioportal.domain.genomic.mutation.usecase.FetchAllMutationsInProfileUseCase;
import org.cbioportal.domain.genomic.mutation.usecase.FetchMetaMutationsUseCase;
import org.cbioportal.domain.genomic.mutation.usecase.MutationUseCases;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

class ColumnStoreMutationControllerTest {

  private FetchMetaMutationsUseCase metaUseCase;
  private FetchAllMutationsInProfileUseCase fetchUseCase;
  private ColumnStoreMutationController controller;

  @BeforeEach
  void setUp() {
    metaUseCase = mock(FetchMetaMutationsUseCase.class);
    fetchUseCase = mock(FetchAllMutationsInProfileUseCase.class);
    controller =
        new ColumnStoreMutationController(
            new MutationUseCases(metaUseCase, fetchUseCase), new ObjectMapper());
  }

  @Test
  void fetchMutationsMetaReturnsCountHeaders() {
    MutationMultipleStudyFilter filter =
        new MutationMultipleStudyFilter(null, List.of("lgg_ucsf_2014_mutations"), List.of(3417));
    when(metaUseCase.execute(filter)).thenReturn(new MutationMeta(61L, 23L));

    ResponseEntity<StreamingResponseBody> resp =
        controller.fetchMutationsInMultipleMolecularProfiles(
            List.of("lgg_ucsf_2014"), filter, ProjectionType.META, 1000, 0, null, "ASC");

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(
        "61",
        resp.getHeaders()
            .getFirst(
                org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil
                    .TOTAL_COUNT_HEADER));
    assertEquals(
        "23",
        resp.getHeaders()
            .getFirst(
                org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil
                    .SAMPLE_COUNT_HEADER));
  }

  @Test
  void fetchMutationsStreamsJsonArray() throws Exception {
    MutationMultipleStudyFilter filter =
        new MutationMultipleStudyFilter(null, List.of("lgg_ucsf_2014_mutations"), List.of(3417));
    Mutation mut =
        Mutation.idOnly("lgg_ucsf_2014_mutations", "P01_Pri", "P01", 3417, "lgg_ucsf_2014");
    when(fetchUseCase.stream(any(), any())).thenReturn(Stream.of(mut));

    ResponseEntity<StreamingResponseBody> resp =
        controller.fetchMutationsInMultipleMolecularProfiles(
            List.of("lgg_ucsf_2014"), filter, ProjectionType.ID, 1000, 0, null, "ASC");

    assertEquals(200, resp.getStatusCode().value());
    assertNotNull(resp.getBody());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    resp.getBody().writeTo(out);
    assertEquals(true, out.toString().contains("3417"));
  }
}
