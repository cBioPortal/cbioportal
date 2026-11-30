package org.cbioportal.application.rest.vcolumnstore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.cbioportal.application.rest.mapper.AlterationCountByGeneMapper;
import org.cbioportal.application.rest.mapper.CaseListDataCountMapper;
import org.cbioportal.application.rest.mapper.ClinicalDataCountItemMapper;
import org.cbioportal.application.rest.mapper.ClinicalEventTypeCountMapper;
import org.cbioportal.application.rest.mapper.CopyNumberCountByGeneMapper;
import org.cbioportal.application.rest.mapper.GenericAssayDataCountItemMapper;
import org.cbioportal.application.rest.mapper.GenomicDataCountItemMapper;
import org.cbioportal.application.rest.mapper.GenomicDataCountMapper;
import org.cbioportal.application.rest.mapper.PatientTreatmentReportMapper;
import org.cbioportal.application.rest.mapper.SampleMapper;
import org.cbioportal.application.rest.mapper.SampleTreatmentReportMapper;
import org.cbioportal.application.rest.response.AlterationCountByGeneDTO;
import org.cbioportal.application.rest.response.CaseListDataCountDTO;
import org.cbioportal.application.rest.response.ClinicalDataCountItemDTO;
import org.cbioportal.application.rest.response.ClinicalEventTypeCountDTO;
import org.cbioportal.application.rest.response.CopyNumberCountByGeneDTO;
import org.cbioportal.application.rest.response.GenericAssayDataCountItemDTO;
import org.cbioportal.application.rest.response.GenomicDataCountDTO;
import org.cbioportal.application.rest.response.GenomicDataCountItemDTO;
import org.cbioportal.application.rest.response.PatientTreatmentReportDTO;
import org.cbioportal.application.rest.response.SampleDTO;
import org.cbioportal.application.rest.response.SampleTreatmentReportDTO;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.studyview.ClinicalDataCountFilter;
import org.cbioportal.domain.studyview.ClinicalDataFilter;
import org.cbioportal.domain.studyview.GenericAssayDataCountFilter;
import org.cbioportal.domain.studyview.GenericAssayDataFilter;
import org.cbioportal.domain.studyview.GenomicDataCountFilter;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.MutationFilterCategorization;
import org.cbioportal.domain.studyview.StudyViewFilter;
import org.cbioportal.domain.studyview.StudyViewService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Study View", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnarStoreStudyViewController {

  private final StudyViewService studyViewService;

  public ColumnarStoreStudyViewController(StudyViewService studyViewService) {
    this.studyViewService = studyViewService;
  }

  @RequestMapping(
      value = "/filtered-samples/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = SampleDTO.class))))
  public ResponseEntity<List<SampleDTO>> fetchFilteredSamples(
      @RequestParam(defaultValue = "false") Boolean negateFilters,
      @RequestBody(required = false) StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        SampleMapper.INSTANCE.toDtos(studyViewService.getFilteredSamples(studyViewFilter)));
  }

  @RequestMapping(
      value = "/mutated-genes/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = AlterationCountByGeneDTO.class))))
  public ResponseEntity<List<AlterationCountByGeneDTO>> fetchMutatedGenes(
      @RequestBody(required = false) StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        AlterationCountByGeneMapper.INSTANCE.toDTOs(
            studyViewService.getMutatedGenes(studyViewFilter)));
  }

  @RequestMapping(
      value = "/molecular-profile-sample-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch sample counts by study view filter")
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array = @ArraySchema(schema = @Schema(implementation = GenomicDataCountDTO.class))))
  public ResponseEntity<List<GenomicDataCountDTO>> fetchMolecularProfileSampleCounts(
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        GenomicDataCountMapper.INSTANCE.toDTOs(
            studyViewService.getMolecularProfileSampleCounts(studyViewFilter)));
  }

  @RequestMapping(
      value = "/cna-genes/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(operationId = "fetchCNAGenes", description = "Fetch copy-number altered genes")
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = CopyNumberCountByGeneDTO.class))))
  public ResponseEntity<List<CopyNumberCountByGeneDTO>> fetchCnaGenes(
      @RequestBody(required = false) StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        CopyNumberCountByGeneMapper.INSTANCE.toDTOs(studyViewService.getCnaGenes(studyViewFilter)));
  }

  @RequestMapping(
      value = "/structuralvariant-genes/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch structural variant genes by study view filter")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = AlterationCountByGeneDTO.class))))
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  public ResponseEntity<List<AlterationCountByGeneDTO>> fetchStructuralVariantGenes(
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        AlterationCountByGeneMapper.INSTANCE.toDTOs(
            studyViewService.getStructuralVariantGenes(studyViewFilter)));
  }

  @RequestMapping(
      value = "/clinical-data-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasPermission(#clinicalDataCountFilter, 'ClinicalDataCountFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = ClinicalDataCountItemDTO.class))))
  public ResponseEntity<List<ClinicalDataCountItemDTO>> fetchClinicalDataCounts(
      @RequestBody(required = false) ClinicalDataCountFilter clinicalDataCountFilter) {
    List<ClinicalDataFilter> attributes = clinicalDataCountFilter.attributes();
    StudyViewFilter studyViewFilter = clinicalDataCountFilter.studyViewFilter();

    if (attributes != null && attributes.size() == 1) {
      studyViewFilter =
          studyViewFilter.withoutClinicalDataFilter(attributes.getFirst().attributeId());
    }
    List<String> attributeIds =
        attributes == null
            ? List.of()
            : attributes.stream().map(ClinicalDataFilter::attributeId).toList();
    List<ClinicalDataCountItem> result =
        studyViewService.getClinicalDataCounts(studyViewFilter, attributeIds);
    return ResponseEntity.ok(ClinicalDataCountItemMapper.INSTANCE.toDTOs(result));
  }

  @RequestMapping(
      value = "/sample-lists-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch case list sample counts by study view filter")
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  public List<CaseListDataCountDTO> fetchCaseListCounts(
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return CaseListDataCountMapper.INSTANCE.toDTOs(
        studyViewService.getCaseListDataCounts(studyViewFilter));
  }

  @RequestMapping(
      value = "/genomic-data-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch genomic data counts by GenomicDataCountFilter")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = GenomicDataCountItemDTO.class))))
  @PreAuthorize("hasPermission(#genomicDataCountFilter, 'GenomicDataCountFilter', 'READ')")
  public ResponseEntity<List<GenomicDataCountItemDTO>> fetchGenomicDataCounts(
      @Parameter(required = true, description = "Genomic data count filter")
          @Valid
          @RequestBody(required = false)
          GenomicDataCountFilter genomicDataCountFilter) {
    List<GenomicDataFilter> genomicDataFilters = genomicDataCountFilter.genomicDataFilters();
    StudyViewFilter studyViewFilter = genomicDataCountFilter.studyViewFilter();

    if (genomicDataFilters != null && genomicDataFilters.size() == 1) {
      GenomicDataFilter first = genomicDataFilters.getFirst();
      studyViewFilter =
          studyViewFilter.withoutGenomicDataFilter(first.hugoGeneSymbol(), first.profileType());
    }

    List<GenomicDataCountItem> result =
        studyViewService.getCNACountsByGeneSpecific(studyViewFilter, genomicDataFilters);
    return ResponseEntity.ok(GenomicDataCountItemMapper.INSTANCE.toDTOs(result));
  }

  @RequestMapping(
      value = "/generic-assay-data-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch generic assay data counts by study view filter")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(
                      schema = @Schema(implementation = GenericAssayDataCountItemDTO.class))))
  @PreAuthorize(
      "hasPermission(#genericAssayDataCountFilter, 'GenericAssayDataCountFilter', 'READ')")
  public ResponseEntity<List<GenericAssayDataCountItemDTO>> fetchGenericAssayDataCounts(
      @Parameter(required = true, description = "Generic assay data count filter")
          @Valid
          @RequestBody(required = false)
          GenericAssayDataCountFilter genericAssayDataCountFilter) {
    if (genericAssayDataCountFilter == null) {
      return ResponseEntity.badRequest().build();
    }

    List<GenericAssayDataFilter> gaFilters =
        genericAssayDataCountFilter.genericAssayDataFilters() == null
            ? List.of()
            : genericAssayDataCountFilter.genericAssayDataFilters();
    String profileType = genericAssayDataCountFilter.profileType();
    StudyViewFilter studyViewFilter = genericAssayDataCountFilter.studyViewFilter();
    if (gaFilters.isEmpty() && !StringUtils.hasText(profileType)) {
      return ResponseEntity.badRequest().build();
    }

    if (gaFilters.size() == 1) {
      studyViewFilter =
          studyViewFilter.withoutGenericAssayDataFilter(gaFilters.getFirst().stableId());
    }

    return ResponseEntity.ok(
        gaFilters.isEmpty()
            ? GenericAssayDataCountItemMapper.INSTANCE.toDTOs(
                studyViewService.getGenericAssayDataCounts(studyViewFilter, profileType))
            : GenericAssayDataCountItemMapper.INSTANCE.toDTOs(
                studyViewService.getGenericAssayDataCounts(studyViewFilter, gaFilters)));
  }

  @RequestMapping(
      value = "/mutation-data-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch mutation data counts by GenomicDataCountFilter")
  @PreAuthorize("hasPermission(#genomicDataCountFilter, 'GenomicDataCountFilter', 'READ')")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = GenomicDataCountItemDTO.class))))
  public ResponseEntity<List<GenomicDataCountItemDTO>> fetchMutationDataCounts(
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection,
      @Parameter(required = true, description = "Genomic data count filter")
          @Valid
          @RequestBody(required = false)
          GenomicDataCountFilter genomicDataCountFilter,
      @Parameter(description = "Flag to include sample ids") @RequestParam(defaultValue = "false")
          boolean includeSampleIds) {
    List<GenomicDataFilter> genomicDataFilters = genomicDataCountFilter.genomicDataFilters();
    StudyViewFilter studyViewFilter = genomicDataCountFilter.studyViewFilter();

    if (genomicDataFilters != null
        && genomicDataFilters.size() == 1
        && projection == ProjectionType.SUMMARY) {
      GenomicDataFilter first = genomicDataFilters.getFirst();
      studyViewFilter =
          studyViewFilter.withoutMutationDataFilter(
              first.hugoGeneSymbol(), first.profileType(), MutationFilterCategorization.MUTATED);
    }

    List<GenomicDataCountItem> result =
        projection == ProjectionType.SUMMARY
            ? studyViewService.getMutationCountsByGeneSpecific(studyViewFilter, genomicDataFilters)
            : studyViewService.getMutationTypeCountsByGeneSpecific(
                studyViewFilter, genomicDataFilters, includeSampleIds);

    return ResponseEntity.ok(GenomicDataCountItemMapper.INSTANCE.toDTOs(result));
  }

  @RequestMapping(
      value = "/clinical-event-type-counts/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get Counts of Clinical Event Types by Study View Filter")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = ClinicalEventTypeCountDTO.class))))
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  public ResponseEntity<List<ClinicalEventTypeCountDTO>> getClinicalEventTypeCounts(
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        ClinicalEventTypeCountMapper.INSTANCE.toDTOs(
            studyViewService.getClinicalEventTypeCounts(studyViewFilter)));
  }

  @RequestMapping(
      value = "/treatments/patient-counts/fetch",
      method = RequestMethod.POST,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get all patient level treatments")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(schema = @Schema(implementation = PatientTreatmentReportDTO.class)))
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  public ResponseEntity<PatientTreatmentReportDTO> fetchPatientTreatmentCounts(
      @RequestParam(name = "tier", required = false, defaultValue = "Agent") String tier,
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        PatientTreatmentReportMapper.INSTANCE.toDTO(
            studyViewService.getPatientTreatmentReport(studyViewFilter)));
  }

  @RequestMapping(
      value = "/treatments/sample-counts/fetch",
      method = RequestMethod.POST,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(schema = @Schema(implementation = SampleTreatmentReportDTO.class)))
  @PreAuthorize("hasPermission(#studyViewFilter, 'StudyViewFilter', 'READ')")
  public ResponseEntity<SampleTreatmentReportDTO> fetchSampleTreatmentCounts(
      @RequestParam(name = "tier", required = false, defaultValue = "Agent") String tier,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection,
      @Parameter(required = true, description = "Study view filter")
          @Valid
          @RequestBody(required = false)
          StudyViewFilter studyViewFilter) {
    return ResponseEntity.ok(
        SampleTreatmentReportMapper.INSTANCE.toDTO(
            studyViewService.getSampleTreatmentReport(studyViewFilter, projection)));
  }
}
