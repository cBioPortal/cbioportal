package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.cohort.SampleFilter;
import org.cbioportal.domain.cohort.usecase.SampleUseCases;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.usecase.GetCancerStudyMetadataUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ColumnStoreSampleControllerTest {

  private ColumnStoreSampleController controller;

  @BeforeEach
  void setUp() {
    SampleUseCases sampleUseCases = mock(SampleUseCases.class, RETURNS_DEEP_STUBS);
    when(sampleUseCases
            .getAllSamplesUseCase()
            .execute(any(), any(), any(), anyInt(), anyInt(), any(), any()))
        .thenReturn(List.of());
    when(sampleUseCases.getMetaSamplesUseCase().execute(any(), any()))
        .thenReturn(new CountMeta(10));
    when(sampleUseCases.fetchSamplesUseCase().execute(any(), any())).thenReturn(List.of());
    when(sampleUseCases.fetchMetaSamplesUseCase().execute(any())).thenReturn(new CountMeta(5));
    when(sampleUseCases
            .getAllSamplesInStudyUseCase()
            .execute(any(), any(), anyInt(), anyInt(), any(), any()))
        .thenReturn(List.of());
    when(sampleUseCases.getMetaSamplesInStudyUseCase().execute(any()))
        .thenReturn(new CountMeta(61));
    when(sampleUseCases
            .getAllSamplesOfPatientInStudyUseCase()
            .execute(any(), any(), any(), anyInt(), anyInt(), any(), any()))
        .thenReturn(List.of());
    when(sampleUseCases.getMetaSamplesOfPatientInStudyUseCase().execute(any(), any()))
        .thenReturn(new CountMeta(2));

    GetCancerStudyMetadataUseCase studyUseCase = mock(GetCancerStudyMetadataUseCase.class);
    CancerStudyMetadata study = mock(CancerStudyMetadata.class);
    when(study.cancerStudyIdentifier()).thenReturn("lgg_ucsf_2014");
    when(studyUseCase.execute(any(), any())).thenReturn(List.of(study));

    controller = new ColumnStoreSampleController(sampleUseCases, studyUseCase);
  }

  @Test
  void allSampleEndpointsHandleSummaryAndMetaProjections() {
    var metaAll = controller.getSamplesByKeyword(null, ProjectionType.META, 100, 0, null, "ASC");
    assertEquals("10", metaAll.getHeaders().getFirst(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER));
    assertEquals(
        200,
        controller
            .getSamplesByKeyword(null, ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getStatusCode()
            .value());

    SampleFilter filter = mock(SampleFilter.class);
    var metaFetch = controller.fetchSamples(filter, ProjectionType.META);
    assertEquals(
        "5", metaFetch.getHeaders().getFirst(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER));
    assertEquals(
        200, controller.fetchSamples(filter, ProjectionType.SUMMARY).getStatusCode().value());

    var metaStudy =
        controller.getAllSamplesInStudy("lgg_ucsf_2014", ProjectionType.META, 100, 0, null, "ASC");
    assertEquals(
        "61", metaStudy.getHeaders().getFirst(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER));
    assertEquals(
        200,
        controller
            .getAllSamplesInStudy("lgg_ucsf_2014", ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getStatusCode()
            .value());

    var metaPatient =
        controller.getAllSamplesOfPatientInStudy(
            "lgg_ucsf_2014", "P01", ProjectionType.META, 100, 0, null, "ASC");
    assertEquals(
        "2", metaPatient.getHeaders().getFirst(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER));
    assertEquals(
        200,
        controller
            .getAllSamplesOfPatientInStudy(
                "lgg_ucsf_2014", "P01", ProjectionType.SUMMARY, 100, 0, null, "ASC")
            .getStatusCode()
            .value());
    assertEquals(
        200, controller.getSampleInStudy("lgg_ucsf_2014", "P01_Pri").getStatusCode().value());
  }
}
