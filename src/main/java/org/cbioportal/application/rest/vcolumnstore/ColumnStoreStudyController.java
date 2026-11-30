package org.cbioportal.application.rest.vcolumnstore;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.availability.SearchKeyword;
import org.cbioportal.application.rest.availability.StudyAvailabilityConfig;
import org.cbioportal.application.rest.availability.UnavailableStudyIdentifiers;
import org.cbioportal.application.rest.mapper.CancerStudyMetadataMapper;
import org.cbioportal.application.rest.response.CancerStudyMetadataDTO;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.usecase.GetCancerStudyMetadataUseCase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Studies", description = " ")
@RestController
@RequestMapping("/api")
public class ColumnStoreStudyController {

  private static final String X_TOTAL_COUNT_HEADER = "X-Total-Count";
  private static final int MAX_PAGE_SIZE = 10_000_000;

  private final GetCancerStudyMetadataUseCase getCancerStudyMetadataUseCase;
  private final PermissionEvaluator permissionEvaluator;
  private final UnavailableStudyIdentifiers unavailableStudyIdentifiers;
  private final boolean studyAvailabilityEnabled;

  public ColumnStoreStudyController(
      GetCancerStudyMetadataUseCase getCancerStudyMetadataUseCase,
      @Autowired(required = false) PermissionEvaluator permissionEvaluator,
      UnavailableStudyIdentifiers unavailableStudyIdentifiers,
      @Value("${" + StudyAvailabilityConfig.ENABLED_PROPERTY + ":false}")
          boolean studyAvailabilityEnabled) {
    this.getCancerStudyMetadataUseCase = getCancerStudyMetadataUseCase;
    this.permissionEvaluator = permissionEvaluator;
    this.unavailableStudyIdentifiers = unavailableStudyIdentifiers;
    this.studyAvailabilityEnabled = studyAvailabilityEnabled;
  }

  @RequestMapping(
      method = RequestMethod.GET,
      value = "/studies",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ApiResponse(
      responseCode = "200",
      description = "OK",
      content =
          @Content(
              array =
                  @ArraySchema(schema = @Schema(implementation = CancerStudyMetadataDTO.class))))
  public ResponseEntity<List<CancerStudyMetadataDTO>> getAllStudies(
      @Parameter(description = "Search keyword that applies to name and cancer type of the studies")
          @SearchKeyword
          @RequestParam(required = false)
          String keyword,
      @Parameter(description = "Level of detail of the response")
          @RequestParam(defaultValue = "SUMMARY")
          ProjectionType projection,
      @Parameter(description = "Name of the property that the result list is sorted by")
          @RequestParam(required = false)
          String sortBy,
      @Parameter(description = "Page size of the result list")
          @Max(MAX_PAGE_SIZE)
          @Min(1)
          @RequestParam(required = false)
          Integer pageSize,
      @Parameter(description = "Page number of the result list")
          @Min(0)
          @RequestParam(required = false)
          Integer pageNumber,
      @Parameter(description = "Direction of the sort") @RequestParam(defaultValue = "ASC")
          String direction) {

    SortAndSearchCriteria sortAndSearchCriteria =
        new SortAndSearchCriteria(
            keyword,
            sortBy != null ? sortBy : "",
            direction,
            pageNumber != null ? pageNumber : 0,
            pageSize != null ? pageSize : 0);

    List<CancerStudyMetadata> studies =
        getCancerStudyMetadataUseCase.execute(projection, sortAndSearchCriteria);

    int totalCount = studies.size();
    if (pageSize != null && pageSize > 0) {
      long offset =
          (pageNumber != null && pageNumber > 0) ? (long) pageSize * (pageNumber - 1) : 0L;
      int fromIndex = (int) Math.min(offset, studies.size());
      int toIndex = (int) Math.min(offset + pageSize, studies.size());
      studies = studies.subList(fromIndex, toIndex);
    }

    HttpHeaders headers = new HttpHeaders();
    if (projection == ProjectionType.META) {
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(totalCount));
      headers.add(X_TOTAL_COUNT_HEADER, String.valueOf(totalCount));
      return ResponseEntity.ok().headers(headers).body(List.of());
    }

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    Map<String, String> unavailable =
        studyAvailabilityEnabled ? unavailableStudyIdentifiers.get() : Map.of();

    List<CancerStudyMetadataDTO> responseBody =
        studies.stream()
            .map(
                study -> {
                  boolean hasReadPermission = true;
                  if (permissionEvaluator != null && authentication != null) {
                    hasReadPermission =
                        permissionEvaluator.hasPermission(
                            authentication, study.cancerStudyIdentifier(), "CancerStudyId", "READ");
                  }
                  hasReadPermission &= !unavailable.containsKey(study.cancerStudyIdentifier());
                  return CancerStudyMetadataMapper.INSTANCE.toDto(study, hasReadPermission);
                })
            .toList();

    return ResponseEntity.ok().headers(headers).body(responseBody);
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @RequestMapping(
      method = RequestMethod.GET,
      value = "/studies/{studyId}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<CancerStudyMetadataDTO> getStudy(@PathVariable String studyId) {
    CancerStudyMetadata study = getCancerStudyMetadataUseCase.getStudy(studyId);
    return ResponseEntity.ok(CancerStudyMetadataMapper.INSTANCE.toDto(study, true));
  }

  @RequestMapping(
      method = RequestMethod.POST,
      value = "/studies/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<CancerStudyMetadataDTO>> fetchStudies(
      @RequestBody(required = false) List<String> studyIds,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    if (studyIds == null || studyIds.isEmpty()) {
      return ResponseEntity.ok(List.of());
    }
    java.util.Set<String> idSet = new java.util.HashSet<>(studyIds);
    List<CancerStudyMetadata> studies =
        getCancerStudyMetadataUseCase.execute(
            projection, new SortAndSearchCriteria(null, "", "ASC", 0, 0));
    List<CancerStudyMetadataDTO> responseBody =
        studies.stream()
            .filter(s -> idSet.contains(s.cancerStudyIdentifier()))
            .map(s -> CancerStudyMetadataMapper.INSTANCE.toDto(s, true))
            .toList();
    return ResponseEntity.ok(responseBody);
  }

  @RequestMapping(method = RequestMethod.GET, value = "/studies/meta")
  public ResponseEntity<Void> getAllStudiesMeta(
      @SearchKeyword @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    SortAndSearchCriteria criteria =
        new SortAndSearchCriteria(keyword, sortBy != null ? sortBy : "", direction, 0, 0);
    List<CancerStudyMetadata> studies =
        getCancerStudyMetadataUseCase.execute(ProjectionType.META, criteria);

    HttpHeaders headers = new HttpHeaders();
    headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(studies.size()));
    headers.add(X_TOTAL_COUNT_HEADER, String.valueOf(studies.size()));
    return ResponseEntity.ok().headers(headers).build();
  }
}
