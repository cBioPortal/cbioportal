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
import java.util.List;
import org.cbioportal.application.rest.mapper.GenericAssayMetaMapper;
import org.cbioportal.application.rest.response.GenericAssayMetaDTO;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.assay.GenericAssayMeta;
import org.cbioportal.domain.assay.GenericAssayMetaFilter;
import org.cbioportal.domain.assay.usecase.GetGenericAssayMetaUseCase;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Tag(name = "Generic Assays", description = " ")
@RestController
@RequestMapping("/api")
@Validated
public class ColumnStoreGenericAssayController {

  private static final int MAX_PAGE_SIZE = 10_000_000;

  private final GetGenericAssayMetaUseCase getGenericAssayMetaUseCase;
  private final ObjectMapper objectMapper;
  private final org.springframework.jdbc.core.simple.JdbcClient jdbcClient;

  public ColumnStoreGenericAssayController(
      GetGenericAssayMetaUseCase getGenericAssayMetaUseCase,
      ObjectMapper objectMapper,
      org.springframework.jdbc.core.simple.JdbcClient jdbcClient) {
    this.getGenericAssayMetaUseCase = getGenericAssayMetaUseCase;
    this.objectMapper = objectMapper;
    this.jdbcClient = jdbcClient;
  }

  @RequestMapping(
      value = {"/generic-assay-meta/fetch", "/generic_assay_meta/fetch"},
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
          @Max(MAX_PAGE_SIZE)
          @Min(1)
          @RequestParam(required = false)
          Integer pageSize,
      @Parameter(description = "Page number of the result list")
          @Min(0)
          @RequestParam(required = false)
          Integer pageNumber,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection) {
    if ((pageSize == null) != (pageNumber == null)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "pageSize and pageNumber must both be supplied together");
    }
    HttpHeaders headers = new HttpHeaders();
    if (pageSize != null && pageNumber != null) {
      int totalCount =
          getGenericAssayMetaUseCase.count(
              genericAssayMetaFilter.genericAssayStableIds(),
              genericAssayMetaFilter.molecularProfileIds(),
              projection,
              searchTerm);
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(totalCount));
    }
    List<GenericAssayMeta> result =
        getGenericAssayMetaUseCase.execute(
            genericAssayMetaFilter.genericAssayStableIds(),
            genericAssayMetaFilter.molecularProfileIds(),
            projection,
            searchTerm,
            pageSize,
            pageNumber);
    return JsonStreamingResponseUtil.streamCollection(
        objectMapper, GenericAssayMetaMapper.INSTANCE.toDTOs(result), headers);
  }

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
      @PathVariable String molecularProfileId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    List<GenericAssayMeta> result =
        getGenericAssayMetaUseCase.execute(null, List.of(molecularProfileId), projection);
    return JsonStreamingResponseUtil.streamCollection(
        objectMapper, GenericAssayMetaMapper.INSTANCE.toDTOs(result), null);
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
      @PathVariable String genericAssayStableId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    List<GenericAssayMeta> result =
        getGenericAssayMetaUseCase.execute(List.of(genericAssayStableId), null, projection);
    return JsonStreamingResponseUtil.streamCollection(
        objectMapper, GenericAssayMetaMapper.INSTANCE.toDTOs(result), null);
  }

  public record GenericAssayDataFilter(
      String sampleListId,
      List<String> sampleIds,
      List<String> genericAssayStableIds,
      List<String> molecularProfileIds) {}

  @RequestMapping(
      value = "/generic-assay-data/{molecularProfileId}/generic-assay/{genericAssayStableId}",
      method = RequestMethod.GET,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<java.util.Map<String, Object>>> getGenericAssayDataByStableId(
      @PathVariable String molecularProfileId,
      @PathVariable String genericAssayStableId,
      @RequestParam(required = false) String sampleListId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    return fetchGenericAssayDataInProfile(
        molecularProfileId,
        new GenericAssayDataFilter(sampleListId, null, List.of(genericAssayStableId), null),
        projection);
  }

  @RequestMapping(
      value = {"/generic_assay_data/fetch", "/generic-assay-data/fetch"},
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<java.util.Map<String, Object>>> fetchGenericAssayDataMultiple(
      @RequestBody(required = false) GenericAssayDataFilter filter,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    if (filter == null
        || filter.molecularProfileIds() == null
        || filter.molecularProfileIds().isEmpty()) {
      return ResponseEntity.ok(List.of());
    }
    return fetchGenericAssayDataInProfile(filter.molecularProfileIds().get(0), filter, projection);
  }

  @RequestMapping(
      value = {
        "/generic_assay_data/{molecularProfileId}/fetch",
        "/generic-assay-data/{molecularProfileId}/fetch"
      },
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<java.util.Map<String, Object>>> fetchGenericAssayDataInProfile(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) GenericAssayDataFilter filter,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    StringBuilder sql =
        new StringBuilder(
            """
                SELECT
                    cancer_study_identifier AS study_id,
                    replaceOne(sample_unique_id, concat(cancer_study_identifier, '_'), '') AS sample_id,
                    replaceOne(patient_unique_id, concat(cancer_study_identifier, '_'), '') AS patient_id,
                    entity_stable_id AS generic_assay_stable_id,
                    value
                FROM generic_assay_data_derived
                WHERE genetic_profile_stable_id = :profileId
                """);
    java.util.Map<String, Object> params = new java.util.LinkedHashMap<>();
    params.put("profileId", molecularProfileId);
    if (filter != null
        && filter.genericAssayStableIds() != null
        && !filter.genericAssayStableIds().isEmpty()) {
      sql.append(" AND entity_stable_id IN (:stableIds)");
      params.put("stableIds", filter.genericAssayStableIds());
    }
    sql.append(" LIMIT 10000");
    List<java.util.Map<String, Object>> list =
        jdbcClient
            .sql(sql.toString())
            .params(params)
            .query(
                (rs, rowNum) -> {
                  java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
                  m.put("molecularProfileId", molecularProfileId);
                  m.put("studyId", rs.getString("study_id"));
                  m.put("sampleId", rs.getString("sample_id"));
                  m.put("patientId", rs.getString("patient_id"));
                  m.put("genericAssayStableId", rs.getString("generic_assay_stable_id"));
                  m.put("value", rs.getObject("value"));
                  return m;
                })
            .list();
    return ResponseEntity.ok(list);
  }
}
