package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.studyview.ClinicalDataCountFilter;
import org.cbioportal.domain.studyview.GenericAssayDataCountFilter;
import org.cbioportal.domain.studyview.GenomicDataCountFilter;
import org.cbioportal.domain.studyview.StudyViewFilter;
import org.cbioportal.domain.studyview.StudyViewService;
import org.cbioportal.domain.treatment.PatientTreatmentReport;
import org.cbioportal.domain.treatment.SampleTreatmentReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ColumnarStoreStudyViewControllerTest {

  private StudyViewService service;
  private ColumnarStoreStudyViewController controller;

  @BeforeEach
  void setUp() {
    service = mock(StudyViewService.class);
    when(service.getFilteredSamples(any())).thenReturn(List.of());
    when(service.getMutatedGenes(any())).thenReturn(List.of());
    when(service.getMolecularProfileSampleCounts(any())).thenReturn(List.of());
    when(service.getCnaGenes(any())).thenReturn(List.of());
    when(service.getStructuralVariantGenes(any())).thenReturn(List.of());
    when(service.getClinicalDataCounts(any(), any())).thenReturn(List.of());
    when(service.getCaseListDataCounts(any())).thenReturn(List.of());
    when(service.getCNACountsByGeneSpecific(any(), any())).thenReturn(List.of());
    when(service.getGenericAssayDataCounts(any(), any(List.class))).thenReturn(List.of());
    when(service.getGenericAssayDataCounts(any(), any(String.class))).thenReturn(List.of());
    when(service.getMutationCountsByGeneSpecific(any(), any())).thenReturn(List.of());
    when(service.getMutationTypeCountsByGeneSpecific(any(), any(), anyBoolean()))
        .thenReturn(List.of());
    when(service.getClinicalEventTypeCounts(any())).thenReturn(List.of());
    when(service.getPatientTreatmentReport(any()))
        .thenReturn(new PatientTreatmentReport(0, 0, List.of()));
    when(service.getSampleTreatmentReport(any(), any()))
        .thenReturn(new SampleTreatmentReport(0, List.of()));
    controller = new ColumnarStoreStudyViewController(service);
  }

  @Test
  void allStudyViewEndpointsReturn200() {
    StudyViewFilter svf = mock(StudyViewFilter.class);
    assertEquals(200, controller.fetchFilteredSamples(false, svf).getStatusCode().value());
    assertEquals(200, controller.fetchMutatedGenes(svf).getStatusCode().value());
    assertEquals(200, controller.fetchMolecularProfileSampleCounts(svf).getStatusCode().value());
    assertEquals(200, controller.fetchCnaGenes(svf).getStatusCode().value());
    assertEquals(200, controller.fetchStructuralVariantGenes(svf).getStatusCode().value());
    assertEquals(
        200,
        controller
            .fetchClinicalDataCounts(new ClinicalDataCountFilter(List.of(), svf))
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .fetchGenomicDataCounts(new GenomicDataCountFilter(List.of(), svf))
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .fetchGenericAssayDataCounts(
                new GenericAssayDataCountFilter(List.of(), "ARMLEVEL_CNA", svf))
            .getStatusCode()
            .value());
    assertEquals(
        400,
        controller
            .fetchGenericAssayDataCounts(new GenericAssayDataCountFilter(List.of(), null, svf))
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .fetchGenericAssayDataCounts(
                new GenericAssayDataCountFilter(
                    List.of(mock(org.cbioportal.domain.studyview.GenericAssayDataFilter.class)),
                    null,
                    svf))
            .getStatusCode()
            .value());
    var cdf = mock(org.cbioportal.domain.studyview.ClinicalDataFilter.class);
    when(cdf.attributeId()).thenReturn("AGE");
    assertEquals(
        200,
        controller
            .fetchClinicalDataCounts(new ClinicalDataCountFilter(List.of(cdf), svf))
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .fetchMutationDataCounts(
                ProjectionType.SUMMARY, new GenomicDataCountFilter(List.of(), svf), false)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller
            .fetchMutationDataCounts(
                ProjectionType.DETAILED, new GenomicDataCountFilter(List.of(), svf), true)
            .getStatusCode()
            .value());
    assertEquals(200, controller.getClinicalEventTypeCounts(svf).getStatusCode().value());
    assertEquals(200, controller.fetchPatientTreatmentCounts("AGENT", svf).getStatusCode().value());
    assertEquals(
        200,
        controller
            .fetchSampleTreatmentCounts("AGENT", ProjectionType.SUMMARY, svf)
            .getStatusCode()
            .value());
  }
}
