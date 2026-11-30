package org.cbioportal.application.rest.vcolumnstore;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Collection;
import org.cbioportal.application.rest.mapper.MutationMapper;
import org.cbioportal.application.rest.response.MutationDTO;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.mutation.MutationMeta;
import org.cbioportal.domain.genomic.mutation.MutationMultipleStudyFilter;
import org.cbioportal.domain.genomic.mutation.MutationQueryOptions;
import org.cbioportal.domain.genomic.mutation.usecase.MutationUseCases;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Tag(name = "Mutations", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnStoreMutationController {

  private static final int MAX_PAGE_SIZE = 10_000_000;

  private final MutationUseCases mutationUseCases;
  private final ObjectMapper objectMapper;

  public ColumnStoreMutationController(
      MutationUseCases mutationUseCases, ObjectMapper objectMapper) {
    this.mutationUseCases = mutationUseCases;
    this.objectMapper = objectMapper;
  }

  @PreAuthorize("hasPermission(#involvedCancerStudies, 'Collection<CancerStudyId>', 'READ')")
  @RequestMapping(
      value = {"/mutations/fetch", "/not-ready-yet/mutations/fetch"},
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(array = @ArraySchema(schema = @Schema(implementation = MutationDTO.class))))
  public ResponseEntity<StreamingResponseBody> fetchMutationsInMultipleMolecularProfiles(
      @Parameter(hidden = true) @RequestAttribute(required = false, value = "involvedCancerStudies")
          Collection<String> involvedCancerStudies,
      @Parameter(hidden = true) @Valid @RequestBody(required = false)
          MutationMultipleStudyFilter filter,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection,
      @Parameter(description = "Page size of the result list")
          @Max(MAX_PAGE_SIZE)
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

    if (projection == ProjectionType.META) {
      HttpHeaders responseHeaders = new HttpHeaders();
      MutationMeta meta = mutationUseCases.fetchMetaMutationsUseCase().execute(filter);
      responseHeaders.add(
          JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      responseHeaders.add(
          JsonStreamingResponseUtil.SAMPLE_COUNT_HEADER, String.valueOf(meta.sampleCount()));
      return new ResponseEntity<>(responseHeaders, HttpStatus.OK);
    }

    MutationQueryOptions options =
        new MutationQueryOptions(projection, pageSize, pageNumber, sortBy, direction, false);

    return JsonStreamingResponseUtil.streamArray(
        objectMapper,
        () -> mutationUseCases.fetchAllMutationsInProfileUseCase().stream(filter, options),
        MutationMapper.INSTANCE::toMutationDTO,
        null);
  }
}
