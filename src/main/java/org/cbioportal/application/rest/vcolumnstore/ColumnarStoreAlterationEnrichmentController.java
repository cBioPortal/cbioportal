package org.cbioportal.application.rest.vcolumnstore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.AlterationEnrichmentMapper;
import org.cbioportal.application.rest.response.AlterationEnrichmentDTO;
import org.cbioportal.domain.genomic.alteration.EnrichmentType;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCaseIdentifier;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCasesGroupAndAlterationTypeFilter;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCasesGroupFilter;
import org.cbioportal.domain.genomic.alteration.usecase.GetAlterationEnrichmentsUseCase;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Alteration Enrichments", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnarStoreAlterationEnrichmentController {

  private final GetAlterationEnrichmentsUseCase getAlterationEnrichmentsUseCase;

  public ColumnarStoreAlterationEnrichmentController(
      GetAlterationEnrichmentsUseCase getAlterationEnrichmentsUseCase) {
    this.getAlterationEnrichmentsUseCase = getAlterationEnrichmentsUseCase;
  }

  @PreAuthorize(
      "hasPermission(#groupsAndAlterationTypes, 'MolecularProfileCasesGroupAndAlterationTypeFilter', 'READ')")
  @RequestMapping(
      value = "/alteration-enrichments/fetch",
      method = RequestMethod.POST,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Fetch alteration enrichments in molecular profiles")
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = AlterationEnrichmentDTO.class))))
  public ResponseEntity<Collection<AlterationEnrichmentDTO>> fetchAlterationEnrichments(
      @Parameter(description = "Type of the enrichment e.g. SAMPLE or PATIENT")
          @RequestParam(defaultValue = "SAMPLE")
          EnrichmentType enrichmentType,
      @Parameter(
              required = true,
              description =
                  "List of groups containing sample identifiers and list of Alteration Types")
          @Valid
          @RequestBody(required = false)
          MolecularProfileCasesGroupAndAlterationTypeFilter groupsAndAlterationTypes) {
    Map<String, List<MolecularProfileCaseIdentifier>> groupCaseIdentifierSet =
        new LinkedHashMap<>();
    if (groupsAndAlterationTypes != null
        && groupsAndAlterationTypes.molecularProfileCasesGroupFilter() != null) {
      for (MolecularProfileCasesGroupFilter group :
          groupsAndAlterationTypes.molecularProfileCasesGroupFilter()) {
        if (group != null && group.name() != null) {
          groupCaseIdentifierSet.put(group.name(), group.molecularProfileCaseIdentifiers());
        }
      }
    }

    return ResponseEntity.ok(
        AlterationEnrichmentMapper.INSTANCE.toDTOs(
            getAlterationEnrichmentsUseCase.execute(
                groupCaseIdentifierSet,
                enrichmentType,
                groupsAndAlterationTypes != null
                    ? groupsAndAlterationTypes.alterationEventTypes()
                    : null)));
  }
}
