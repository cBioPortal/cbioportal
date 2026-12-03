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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Arrays;
import java.util.List;
import org.cbioportal.application.rest.mapper.GenericAssayMetaMapper;
import org.cbioportal.application.rest.response.GenericAssayMetaDTO;
import org.cbioportal.domain.generic_assay.usecase.GetGenericAssayMetaUseCase;
import org.cbioportal.legacy.model.meta.GenericAssayMeta;
import org.cbioportal.legacy.web.config.PublicApiTags;
import org.cbioportal.legacy.web.config.annotation.PublicApi;
import org.cbioportal.legacy.web.parameter.GenericAssayMetaFilter;
import org.cbioportal.legacy.web.parameter.HeaderKeyConstants;
import org.cbioportal.legacy.web.parameter.PagingConstants;
import org.cbioportal.legacy.web.parameter.Projection;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * REST controller for retrieving generic assay meta data from ClickHouse column-store database.
 *
 * <p>Provides endpoints to fetch generic assay meta data by molecular profile ID or stable ID,
 * leveraging the {@link GetGenericAssayMetaUseCase} for the core logic.
 */
@PublicApi
@Tag(name = PublicApiTags.GENERIC_ASSAYS, description = " ")
@RestController
@RequestMapping("/api")
@Validated
public class ColumnStoreGenericAssayController {

  private final GetGenericAssayMetaUseCase getGenericAssayMetaUseCase;
  private final ObjectMapper objectMapper;

  public ColumnStoreGenericAssayController(
      GetGenericAssayMetaUseCase getGenericAssayMetaUseCase, ObjectMapper objectMapper) {
    this.getGenericAssayMetaUseCase = getGenericAssayMetaUseCase;
    this.objectMapper = objectMapper;
  }

  @PreAuthorize(
      "hasPermission(#genericAssayMetaFilter, 'GenericAssayMetaFilter',"
          + " T(org.cbioportal.legacy.utils.security.AccessLevel).READ)")
  @RequestMapping(
      value = "/generic-assay-meta/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch meta data for generic-assay by ID")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array = @ArraySchema(schema = @Schema(implementation = GenericAssayMetaDTO.class))))
  public ResponseEntity<StreamingResponseBody> fetchGenericAssayMeta(
      @Parameter(required = true, description = "List of Molecular Profile ID or List of Stable ID")
          @Valid
          @RequestBody
          GenericAssayMetaFilter genericAssayMetaFilter,
      @Parameter(description = "Search keyword that applies to stable ID, name, and description")
          @RequestParam(required = false)
          String searchTerm,
      @Parameter(description = "Page size of the result list")
          @Max(PagingConstants.MAX_PAGE_SIZE)
          @Min(PagingConstants.MIN_PAGE_SIZE)
          @RequestParam(required = false)
          Integer pageSize,
      @Parameter(description = "Page number of the result list")
          @Min(PagingConstants.MIN_PAGE_NUMBER)
          @RequestParam(required = false)
          Integer pageNumber,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          Projection projection) {
    if ((pageSize == null) != (pageNumber == null)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "pageSize and pageNumber must both be supplied together");
    }
    // Only compute a total count when the caller is actually paging; legacy callers that
    // just want the full list (e.g. patient view) shouldn't pay for an extra count query.
    Integer totalCount =
        pageSize != null && pageNumber != null
            ? getGenericAssayMetaUseCase.count(
                genericAssayMetaFilter.getGenericAssayStableIds(),
                genericAssayMetaFilter.getMolecularProfileIds(),
                projection.name(),
                searchTerm)
            : null;
    List<GenericAssayMeta> result =
        getGenericAssayMetaUseCase.execute(
            genericAssayMetaFilter.getGenericAssayStableIds(),
            genericAssayMetaFilter.getMolecularProfileIds(),
            projection.name(),
            searchTerm,
            pageSize,
            pageNumber);
    return streamJson(GenericAssayMetaMapper.INSTANCE.toDTOs(result), totalCount);
  }

  @PreAuthorize(
      "hasPermission(#molecularProfileId, 'MolecularProfileId',"
          + " T(org.cbioportal.legacy.utils.security.AccessLevel).READ)")
  @RequestMapping(
      value = "/generic-assay-meta/{molecularProfileId}",
      method = RequestMethod.GET,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch meta data for generic-assay by ID")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array = @ArraySchema(schema = @Schema(implementation = GenericAssayMetaDTO.class))))
  public ResponseEntity<StreamingResponseBody> getGenericAssayMeta(
      @Parameter(required = true, description = "Molecular Profile ID") @PathVariable
          String molecularProfileId,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          Projection projection) {
    return streamJson(
        GenericAssayMetaMapper.INSTANCE.toDTOs(
            getGenericAssayMetaUseCase.execute(
                null, Arrays.asList(molecularProfileId), projection.name())),
        null);
  }

  @RequestMapping(
      value = "/generic-assay-meta/generic-assay/{genericAssayStableId}",
      method = RequestMethod.GET,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch meta data for generic-assay by ID")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array = @ArraySchema(schema = @Schema(implementation = GenericAssayMetaDTO.class))))
  public ResponseEntity<StreamingResponseBody> getGenericAssayMetaByStableId(
      @Parameter(required = false, description = "Generic Assay stable ID") @PathVariable
          String genericAssayStableId,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          Projection projection) {
    return streamJson(
        GenericAssayMetaMapper.INSTANCE.toDTOs(
            getGenericAssayMetaUseCase.execute(
                Arrays.asList(genericAssayStableId), null, projection.name())),
        null);
  }

  private ResponseEntity<StreamingResponseBody> streamJson(
      List<GenericAssayMetaDTO> data, Integer totalCount) {
    HttpHeaders headers = new HttpHeaders();
    if (totalCount != null) {
      headers.add(HeaderKeyConstants.TOTAL_COUNT, totalCount.toString());
    }
    return ResponseEntity.ok()
        .headers(headers)
        .contentType(MediaType.APPLICATION_JSON)
        .body(outputStream -> objectMapper.writeValue(outputStream, data));
  }
}
