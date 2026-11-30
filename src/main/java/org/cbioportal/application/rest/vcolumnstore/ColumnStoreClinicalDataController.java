package org.cbioportal.application.rest.vcolumnstore;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.cbioportal.application.rest.mapper.ClinicalDataMapper;
import org.cbioportal.application.rest.response.ClinicalDataDTO;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.clinical.ClinicalDataMultiStudyFilter;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataMetaUseCase;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataUseCase;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Tag(name = "Clinical Data", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnStoreClinicalDataController {

  private final FetchClinicalDataMetaUseCase fetchClinicalDataMetaUseCase;
  private final FetchClinicalDataUseCase fetchClinicalDataUseCase;
  private final ObjectMapper objectMapper;

  public ColumnStoreClinicalDataController(
      FetchClinicalDataMetaUseCase fetchClinicalDataMetaUseCase,
      FetchClinicalDataUseCase fetchClinicalDataUseCase,
      ObjectMapper objectMapper) {
    this.fetchClinicalDataMetaUseCase = fetchClinicalDataMetaUseCase;
    this.fetchClinicalDataUseCase = fetchClinicalDataUseCase;
    this.objectMapper = objectMapper;
  }

  @PreAuthorize(
      "hasPermission(#clinicalDataMultiStudyFilter, 'ClinicalDataMultiStudyFilter', 'READ')")
  @RequestMapping(
      method = RequestMethod.POST,
      value = {"/clinical-data/fetch", "/not-ready-yet/clinical-data/fetch"},
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch clinical data by patient IDs or sample IDs (all studies)")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(array = @ArraySchema(schema = @Schema(implementation = ClinicalDataDTO.class))))
  public ResponseEntity<StreamingResponseBody> fetchClinicalData(
      @Parameter(description = "Type of the clinical data") @RequestParam(defaultValue = "SAMPLE")
          ClinicalDataType clinicalDataType,
      @Parameter(
              required = true,
              description = "List of patient or sample identifiers and attribute IDs")
          @Valid
          @RequestBody(required = false)
          ClinicalDataMultiStudyFilter clinicalDataMultiStudyFilter,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection) {

    if (projection == ProjectionType.META) {
      HttpHeaders responseHeaders = new HttpHeaders();
      int totalCount =
          fetchClinicalDataMetaUseCase.execute(clinicalDataMultiStudyFilter, clinicalDataType);
      responseHeaders.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(totalCount));
      return new ResponseEntity<>(responseHeaders, HttpStatus.OK);
    }

    return JsonStreamingResponseUtil.streamArray(
        objectMapper,
        () ->
            fetchClinicalDataUseCase.stream(
                clinicalDataMultiStudyFilter, clinicalDataType, projection),
        ClinicalDataMapper.INSTANCE::toClinicalDataDTO,
        null);
  }
}
