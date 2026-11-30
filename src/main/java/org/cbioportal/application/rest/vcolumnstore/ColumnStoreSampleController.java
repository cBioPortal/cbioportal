package org.cbioportal.application.rest.vcolumnstore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.cbioportal.application.rest.mapper.SampleMapper;
import org.cbioportal.application.rest.response.SampleDTO;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.cohort.SampleFilter;
import org.cbioportal.domain.cohort.usecase.SampleUseCases;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.usecase.GetCancerStudyMetadataUseCase;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Samples", description = " ")
@RestController
@RequestMapping("/api")
@Validated
public class ColumnStoreSampleController {

  public static final int SAMPLE_MAX_PAGE_SIZE = 10_000_000;
  private static final String SAMPLE_DEFAULT_PAGE_SIZE = "10000000";

  private final SampleUseCases sampleUseCases;
  private final GetCancerStudyMetadataUseCase getCancerStudyMetadataUseCase;

  public ColumnStoreSampleController(
      SampleUseCases sampleUseCases, GetCancerStudyMetadataUseCase getCancerStudyMetadataUseCase) {
    this.sampleUseCases = sampleUseCases;
    this.getCancerStudyMetadataUseCase = getCancerStudyMetadataUseCase;
  }

  @RequestMapping(
      method = RequestMethod.GET,
      value = "/samples",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get all samples matching keyword")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = SampleDTO.class))))
  public ResponseEntity<List<SampleDTO>> getSamplesByKeyword(
      @Parameter(description = "Search keyword that applies to the study ID")
          @RequestParam(required = false)
          String keyword,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection,
      @Parameter(description = "Page size of the result list")
          @Max(SAMPLE_MAX_PAGE_SIZE)
          @Min(1)
          @RequestParam(defaultValue = "10000000")
          Integer pageSize,
      @Parameter(description = "Page number of the result list")
          @Min(0)
          @RequestParam(defaultValue = "0")
          Integer pageNumber,
      @Parameter(description = "Name of the property that the result list is sorted by")
          @RequestParam(required = false)
          String sortBy,
      @Parameter(description = "Direction of the sort") @RequestParam(defaultValue = "ASC")
          String direction) {

    List<String> authorizedStudyIds =
        getCancerStudyMetadataUseCase
            .execute(ProjectionType.SUMMARY, SortAndSearchCriteria.NONE)
            .stream()
            .map(CancerStudyMetadata::cancerStudyIdentifier)
            .toList();

    if (projection == ProjectionType.META) {
      HttpHeaders responseHeaders = new HttpHeaders();
      CountMeta meta = sampleUseCases.getMetaSamplesUseCase().execute(keyword, authorizedStudyIds);
      responseHeaders.add(
          JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      return new ResponseEntity<>(responseHeaders, HttpStatus.OK);
    }

    List<Sample> samples =
        sampleUseCases
            .getAllSamplesUseCase()
            .execute(
                keyword, authorizedStudyIds, projection, pageSize, pageNumber, sortBy, direction);
    return ResponseEntity.ok(SampleMapper.INSTANCE.toDtos(samples));
  }

  @PreAuthorize("hasPermission(#sampleFilter, 'SampleFilter', 'READ')")
  @RequestMapping(
      value = "/samples/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch samples by ID")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = SampleDTO.class))))
  public ResponseEntity<List<SampleDTO>> fetchSamples(
      @Parameter(required = true, description = "List of sample identifiers")
          @Valid
          @RequestBody(required = false)
          SampleFilter sampleFilter,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection) {
    if (projection == ProjectionType.META) {
      HttpHeaders headers = new HttpHeaders();
      CountMeta meta = sampleUseCases.fetchMetaSamplesUseCase().execute(sampleFilter);
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      return new ResponseEntity<>(headers, HttpStatus.OK);
    }
    List<Sample> samples = sampleUseCases.fetchSamplesUseCase().execute(sampleFilter, projection);
    return ResponseEntity.ok(SampleMapper.INSTANCE.toDtos(samples));
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @RequestMapping(
      method = RequestMethod.GET,
      value = "/studies/{studyId}/samples",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get all samples in a study")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = SampleDTO.class))))
  public ResponseEntity<List<SampleDTO>> getAllSamplesInStudy(
      @PathVariable String studyId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @Max(SAMPLE_MAX_PAGE_SIZE) @Min(1) @RequestParam(defaultValue = SAMPLE_DEFAULT_PAGE_SIZE)
          Integer pageSize,
      @Min(0) @RequestParam(defaultValue = "0") Integer pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    if (projection == ProjectionType.META) {
      HttpHeaders headers = new HttpHeaders();
      CountMeta meta = sampleUseCases.getMetaSamplesInStudyUseCase().execute(studyId);
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      return new ResponseEntity<>(headers, HttpStatus.OK);
    }
    List<Sample> samples =
        sampleUseCases
            .getAllSamplesInStudyUseCase()
            .execute(studyId, projection, pageSize, pageNumber, sortBy, direction);
    return ResponseEntity.ok(SampleMapper.INSTANCE.toDtos(samples));
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @RequestMapping(
      method = RequestMethod.GET,
      value = "/studies/{studyId}/samples/{sampleId}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get a sample in a study")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(schema = @Schema(implementation = SampleDTO.class)))
  public ResponseEntity<SampleDTO> getSampleInStudy(
      @PathVariable String studyId, @PathVariable String sampleId) {
    return ResponseEntity.ok(
        SampleMapper.INSTANCE.toSampleDTO(
            sampleUseCases.getSampleInStudyUseCase().execute(studyId, sampleId)));
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @RequestMapping(
      method = RequestMethod.GET,
      value = "/studies/{studyId}/patients/{patientId}/samples",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Get all samples of a patient in a study")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = SampleDTO.class))))
  public ResponseEntity<List<SampleDTO>> getAllSamplesOfPatientInStudy(
      @PathVariable String studyId,
      @PathVariable String patientId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @Max(SAMPLE_MAX_PAGE_SIZE) @Min(1) @RequestParam(defaultValue = SAMPLE_DEFAULT_PAGE_SIZE)
          Integer pageSize,
      @Min(0) @RequestParam(defaultValue = "0") Integer pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    if (projection == ProjectionType.META) {
      HttpHeaders headers = new HttpHeaders();
      CountMeta meta =
          sampleUseCases.getMetaSamplesOfPatientInStudyUseCase().execute(studyId, patientId);
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      return new ResponseEntity<>(headers, HttpStatus.OK);
    }
    List<Sample> samples =
        sampleUseCases
            .getAllSamplesOfPatientInStudyUseCase()
            .execute(studyId, patientId, projection, pageSize, pageNumber, sortBy, direction);
    return ResponseEntity.ok(SampleMapper.INSTANCE.toDtos(samples));
  }
}
