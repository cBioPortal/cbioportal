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
import org.cbioportal.application.rest.mapper.ClinicalDataEnrichmentMapper;
import org.cbioportal.application.rest.response.ClinicalDataEnrichmentDTO;
import org.cbioportal.domain.clinical.GroupFilter;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataEnrichmentsUseCase;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Clinical Data Enrichments", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnStoreClinicalDataEnrichmentController {

  private final FetchClinicalDataEnrichmentsUseCase fetchClinicalDataEnrichmentsUseCase;

  public ColumnStoreClinicalDataEnrichmentController(
      FetchClinicalDataEnrichmentsUseCase fetchClinicalDataEnrichmentsUseCase) {
    this.fetchClinicalDataEnrichmentsUseCase = fetchClinicalDataEnrichmentsUseCase;
  }

  @PreAuthorize("hasPermission(#groupFilter, 'GroupFilter', 'READ')")
  @RequestMapping(
      method = RequestMethod.POST,
      value = "/not-ready-yet/clinical-data-enrichments/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(description = "Fetch clinical data enrichments for the sample groups")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = ClinicalDataEnrichmentDTO.class))))
  public ResponseEntity<List<ClinicalDataEnrichmentDTO>> fetchClinicalEnrichments(
      @Parameter(required = true, description = "Group filter with sample identifiers")
          @Valid
          @RequestBody(required = false)
          GroupFilter groupFilter) {
    return ResponseEntity.ok(
        ClinicalDataEnrichmentMapper.INSTANCE.toDTOs(
            fetchClinicalDataEnrichmentsUseCase.execute(groupFilter)));
  }
}
