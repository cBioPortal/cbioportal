package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.availability.UnavailableStudyIdentifiers;
import org.cbioportal.application.rest.response.CancerStudyMetadataDTO;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.usecase.GetCancerStudyMetadataUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class ColumnStoreStudyControllerTest {

  private GetCancerStudyMetadataUseCase useCase;
  private UnavailableStudyIdentifiers unavailable;
  private ColumnStoreStudyController controller;

  @BeforeEach
  void setUp() {
    useCase = mock(GetCancerStudyMetadataUseCase.class);
    unavailable = mock(UnavailableStudyIdentifiers.class);
    when(unavailable.get()).thenReturn(Map.of());
    controller = new ColumnStoreStudyController(useCase, null, unavailable, false);
  }

  @Test
  void fetchStudiesReturnsEmptyListWhenInputIsNullOrEmpty() {
    ResponseEntity<List<CancerStudyMetadataDTO>> nullResp =
        controller.fetchStudies(null, ProjectionType.SUMMARY);
    ResponseEntity<List<CancerStudyMetadataDTO>> emptyResp =
        controller.fetchStudies(List.of(), ProjectionType.SUMMARY);

    assertEquals(200, nullResp.getStatusCode().value());
    assertTrue(nullResp.getBody().isEmpty());
    assertEquals(200, emptyResp.getStatusCode().value());
    assertTrue(emptyResp.getBody().isEmpty());
  }

  @Test
  void fetchStudiesFiltersByRequestedStudyIds() {
    CancerStudyMetadata studyA = mock(CancerStudyMetadata.class);
    when(studyA.cancerStudyIdentifier()).thenReturn("lgg_ucsf_2014");
    CancerStudyMetadata studyB = mock(CancerStudyMetadata.class);
    when(studyB.cancerStudyIdentifier()).thenReturn("other_study");

    when(useCase.execute(eq(ProjectionType.SUMMARY), any())).thenReturn(List.of(studyA, studyB));

    ResponseEntity<List<CancerStudyMetadataDTO>> resp =
        controller.fetchStudies(List.of("lgg_ucsf_2014"), ProjectionType.SUMMARY);

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(1, resp.getBody().size());
    assertEquals("lgg_ucsf_2014", resp.getBody().get(0).studyId());
  }

  @Test
  void getAllStudiesGetStudyAndMetaWork() {
    CancerStudyMetadata studyA = mock(CancerStudyMetadata.class);
    when(studyA.cancerStudyIdentifier()).thenReturn("lgg_ucsf_2014");
    when(useCase.execute(any(), any())).thenReturn(List.of(studyA));
    when(useCase.getStudy("lgg_ucsf_2014")).thenReturn(studyA);

    var summary = controller.getAllStudies(null, ProjectionType.SUMMARY, null, 10, 1, "ASC");
    assertEquals(200, summary.getStatusCode().value());
    assertEquals(1, summary.getBody().size());

    var meta = controller.getAllStudies(null, ProjectionType.META, null, null, null, "ASC");
    assertEquals(200, meta.getStatusCode().value());
    assertTrue(meta.getBody().isEmpty());

    var one = controller.getStudy("lgg_ucsf_2014");
    assertEquals(200, one.getStatusCode().value());

    var metaOnly = controller.getAllStudiesMeta(null, null, "ASC");
    assertEquals(200, metaOnly.getStatusCode().value());
  }
}
