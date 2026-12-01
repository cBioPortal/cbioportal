package org.cbioportal.application.rest.vcolumnstore;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.DiscreteCopyNumberDataMapper;
import org.cbioportal.application.rest.mapper.MutationMapper;
import org.cbioportal.application.rest.streaming.JsonStreamingResponseUtil;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.genomic.cna.repository.CnaRepository;
import org.cbioportal.domain.genomic.mutation.MutationMeta;
import org.cbioportal.domain.genomic.mutation.MutationMultipleStudyFilter;
import org.cbioportal.domain.genomic.mutation.MutationQueryOptions;
import org.cbioportal.domain.genomic.mutation.SampleMolecularIdentifier;
import org.cbioportal.domain.genomic.mutation.usecase.MutationUseCases;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api")
public class ColumnStoreMolecularProfileAndMutationController {

  private final JdbcClient jdbcClient;
  private final MutationUseCases mutationUseCases;
  private final CnaRepository cnaRepository;
  private final ObjectMapper objectMapper;

  public ColumnStoreMolecularProfileAndMutationController(
      JdbcClient jdbcClient,
      MutationUseCases mutationUseCases,
      CnaRepository cnaRepository,
      ObjectMapper objectMapper) {
    this.jdbcClient = jdbcClient;
    this.mutationUseCases = mutationUseCases;
    this.cnaRepository = cnaRepository;
    this.objectMapper = objectMapper;
  }

  public record MolecularProfileDTO(
      String molecularProfileId,
      String studyId,
      String molecularAlterationType,
      String datatype,
      String name,
      String description,
      Boolean showProfileInAnalysisTab,
      Boolean patientLevel,
      Double pivotThreshold,
      Integer sortOrder,
      Object study) {
    public MolecularProfileDTO(
        String molecularProfileId,
        String studyId,
        String molecularAlterationType,
        String datatype,
        String name,
        String description,
        Boolean showProfileInAnalysisTab,
        Boolean patientLevel) {
      this(
          molecularProfileId,
          studyId,
          molecularAlterationType,
          datatype,
          name,
          description,
          showProfileInAnalysisTab,
          patientLevel,
          null,
          null,
          null);
    }
  }

  public record MolecularProfileFilter(List<String> studyIds, List<String> molecularProfileIds) {}

  @GetMapping(value = "/molecular-profiles", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<MolecularProfileDTO>> getAllMolecularProfiles(
      @RequestParam(required = false) String studyId) {
    String sql =
        studyId == null || studyId.isBlank()
            ? """
            SELECT
                gp.stable_id AS molecular_profile_id,
                cs.cancer_study_identifier AS study_id,
                gp.genetic_alteration_type AS molecular_alteration_type,
                gp.datatype,
                gp.name,
                gp.description,
                gp.show_profile_in_analysis_tab,
                gp.patient_level
            FROM genetic_profile gp
            INNER JOIN cancer_study cs ON gp.cancer_study_id = cs.cancer_study_id
            LIMIT 1000
            """
            : """
            SELECT
                gp.stable_id AS molecular_profile_id,
                cs.cancer_study_identifier AS study_id,
                gp.genetic_alteration_type AS molecular_alteration_type,
                gp.datatype,
                gp.name,
                gp.description,
                gp.show_profile_in_analysis_tab,
                gp.patient_level
            FROM genetic_profile gp
            INNER JOIN cancer_study cs ON gp.cancer_study_id = cs.cancer_study_id
            WHERE cs.cancer_study_identifier = :studyId
            """;
    try {
      var spec = jdbcClient.sql(sql);
      if (studyId != null && !studyId.isBlank()) {
        spec.param("studyId", studyId);
      }
      List<MolecularProfileDTO> profiles =
          spec.query(
                  (rs, rowNum) ->
                      new MolecularProfileDTO(
                          rs.getString("molecular_profile_id"),
                          rs.getString("study_id"),
                          rs.getString("molecular_alteration_type"),
                          rs.getString("datatype"),
                          rs.getString("name"),
                          rs.getString("description"),
                          rs.getBoolean("show_profile_in_analysis_tab"),
                          rs.getBoolean("patient_level")))
              .list();
      return ResponseEntity.ok(profiles);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/molecular-profiles/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<MolecularProfileDTO>> fetchMolecularProfilesPost(
      @RequestBody(required = false) MolecularProfileFilter filter,
      @RequestParam(defaultValue = "SUMMARY") String projection) {

    boolean hasStudies =
        filter != null && filter.studyIds() != null && !filter.studyIds().isEmpty();
    boolean hasProfiles =
        filter != null
            && filter.molecularProfileIds() != null
            && !filter.molecularProfileIds().isEmpty();

    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                gp.stable_id AS molecular_profile_id,
                cs.cancer_study_identifier AS study_id,
                gp.genetic_alteration_type AS molecular_alteration_type,
                gp.datatype,
                gp.name,
                gp.description,
                gp.show_profile_in_analysis_tab,
                gp.patient_level
            FROM genetic_profile gp
            INNER JOIN cancer_study cs ON gp.cancer_study_id = cs.cancer_study_id
            WHERE 1=1
            """);

    if (hasStudies) {
      sql.append(" AND cs.cancer_study_identifier IN (:studyIds)");
    }
    if (hasProfiles) {
      sql.append(" AND gp.stable_id IN (:profileIds)");
    }

    try {
      var spec = jdbcClient.sql(sql.toString());
      if (hasStudies) {
        spec.param("studyIds", filter.studyIds());
      }
      if (hasProfiles) {
        spec.param("profileIds", filter.molecularProfileIds());
      }

      List<MolecularProfileDTO> list =
          spec.query(
                  (rs, rowNum) ->
                      new MolecularProfileDTO(
                          rs.getString("molecular_profile_id"),
                          rs.getString("study_id"),
                          rs.getString("molecular_alteration_type"),
                          rs.getString("datatype"),
                          rs.getString("name"),
                          rs.getString("description"),
                          rs.getBoolean("show_profile_in_analysis_tab"),
                          rs.getBoolean("patient_level")))
              .list();

      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(
      value = "/studies/{studyId}/molecular-profiles",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<MolecularProfileDTO>> getMolecularProfilesInStudy(
      @PathVariable String studyId) {
    return getAllMolecularProfiles(studyId);
  }

  public record MutationFilter(
      String sampleListId, List<String> sampleIds, List<Integer> entrezGeneIds) {}

  @GetMapping(
      value = "/molecular-profiles/{molecularProfileId}/mutations",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<StreamingResponseBody> getMutationsInMolecularProfile(
      @PathVariable String molecularProfileId,
      @RequestParam String sampleListId,
      @RequestParam(required = false) Integer entrezGeneId,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @RequestParam(defaultValue = "10000000") Integer pageSize,
      @RequestParam(defaultValue = "0") Integer pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    MutationFilter filter =
        new MutationFilter(sampleListId, null, entrezGeneId != null ? List.of(entrezGeneId) : null);
    return fetchMutationsInMolecularProfile(
        molecularProfileId, filter, projection, pageSize, pageNumber, sortBy, direction);
  }

  @PostMapping(
      value = "/molecular-profiles/{molecularProfileId}/mutations/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<StreamingResponseBody> fetchMutationsInMolecularProfile(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) MutationFilter filter,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
      @RequestParam(defaultValue = "10000000") Integer pageSize,
      @RequestParam(defaultValue = "0") Integer pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {

    List<String> sampleIds = null;
    if (filter != null && filter.sampleIds() != null && !filter.sampleIds().isEmpty()) {
      sampleIds = filter.sampleIds();
    } else if (filter != null
        && filter.sampleListId() != null
        && !filter.sampleListId().isBlank()) {
      String sql =
          """
          SELECT s.stable_id
          FROM sample_list sl
          INNER JOIN sample_list_list sll ON sl.list_id = sll.list_id
          INNER JOIN sample s ON sll.sample_id = s.internal_id
          WHERE sl.stable_id = :id
          """;
      sampleIds = jdbcClient.sql(sql).param("id", filter.sampleListId()).query(String.class).list();
    }

    List<SampleMolecularIdentifier> smis =
        sampleIds != null
            ? sampleIds.stream()
                .map(sid -> new SampleMolecularIdentifier(molecularProfileId, sid))
                .toList()
            : null;

    MutationMultipleStudyFilter multiFilter =
        new MutationMultipleStudyFilter(
            smis,
            smis == null ? List.of(molecularProfileId) : null,
            filter != null ? filter.entrezGeneIds() : null);

    if (projection == ProjectionType.META) {
      HttpHeaders responseHeaders = new HttpHeaders();
      MutationMeta meta = mutationUseCases.fetchMetaMutationsUseCase().execute(multiFilter);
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
        () -> mutationUseCases.fetchAllMutationsInProfileUseCase().stream(multiFilter, options),
        MutationMapper.INSTANCE::toMutationDTO,
        null);
  }

  @GetMapping(
      value = "/molecular-profiles/{molecularProfileId}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<MolecularProfileDTO> getMolecularProfile(
      @PathVariable String molecularProfileId) {
    String sql =
        """
        SELECT
            gp.stable_id AS molecular_profile_id,
            cs.cancer_study_identifier AS study_id,
            gp.genetic_alteration_type AS molecular_alteration_type,
            gp.datatype,
            gp.name,
            gp.description,
            gp.show_profile_in_analysis_tab,
            gp.patient_level
        FROM genetic_profile gp
        INNER JOIN cancer_study cs ON gp.cancer_study_id = cs.cancer_study_id
        WHERE gp.stable_id = :id
        LIMIT 1
        """;
    return jdbcClient
        .sql(sql)
        .param("id", molecularProfileId)
        .query(
            (rs, rowNum) ->
                new MolecularProfileDTO(
                    rs.getString("molecular_profile_id"),
                    rs.getString("study_id"),
                    rs.getString("molecular_alteration_type"),
                    rs.getString("datatype"),
                    rs.getString("name"),
                    rs.getString("description"),
                    rs.getBoolean("show_profile_in_analysis_tab"),
                    rs.getBoolean("patient_level")))
        .optional()
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  private static List<Integer> resolveDiscreteCnaEventTypes(String eventType) {
    if (eventType == null || "ALL".equalsIgnoreCase(eventType)) {
      return List.of(-2, -1, 0, 1, 2);
    }
    return switch (eventType.toUpperCase()) {
      case "HOMDEL_AND_AMP" -> List.of(-2, 2);
      case "HOMDEL" -> List.of(-2);
      case "AMP" -> List.of(2);
      case "GAIN" -> List.of(1);
      case "HETLOSS" -> List.of(-1);
      case "DIPLOID" -> List.of(0);
      default -> List.of(-2, 2);
    };
  }

  @GetMapping(
      value = "/molecular-profiles/{molecularProfileId}/discrete-copy-number",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<StreamingResponseBody> getDiscreteCopyNumbers(
      @PathVariable String molecularProfileId,
      @RequestParam String sampleListId,
      @RequestParam(defaultValue = "HOMDEL_AND_AMP") String discreteCopyNumberEventType,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    MutationFilter filter = new MutationFilter(sampleListId, null, null);
    return fetchDiscreteCopyNumbers(
        molecularProfileId, filter, discreteCopyNumberEventType, projection);
  }

  @PostMapping(
      value = "/molecular-profiles/{molecularProfileId}/discrete-copy-number/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<StreamingResponseBody> fetchDiscreteCopyNumbers(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) MutationFilter filter,
      @RequestParam(defaultValue = "HOMDEL_AND_AMP") String discreteCopyNumberEventType,
      @RequestParam(defaultValue = "SUMMARY") ProjectionType projection) {
    List<Integer> altTypes = resolveDiscreteCnaEventTypes(discreteCopyNumberEventType);
    List<Integer> geneIds = filter != null ? filter.entrezGeneIds() : null;
    boolean useSampleList =
        filter != null && filter.sampleListId() != null && !filter.sampleListId().isBlank();
    List<String> sampleIds = filter != null ? filter.sampleIds() : null;

    if (projection == ProjectionType.META) {
      CountMeta meta =
          useSampleList
              ? cnaRepository.getMetaDiscreteCopyNumbersBySampleListId(
                  molecularProfileId, filter.sampleListId(), geneIds, altTypes)
              : cnaRepository.getMetaDiscreteCopyNumbersBySampleIds(
                  molecularProfileId, sampleIds != null ? sampleIds : List.of(), geneIds, altTypes);
      HttpHeaders headers = new HttpHeaders();
      headers.add(JsonStreamingResponseUtil.TOTAL_COUNT_HEADER, String.valueOf(meta.totalCount()));
      return new ResponseEntity<>(headers, HttpStatus.OK);
    }

    return JsonStreamingResponseUtil.streamArray(
        objectMapper,
        () ->
            useSampleList
                ? cnaRepository.streamDiscreteCopyNumbersBySampleListId(
                    molecularProfileId, filter.sampleListId(), geneIds, altTypes, projection)
                : cnaRepository.streamDiscreteCopyNumbersBySampleIds(
                    molecularProfileId,
                    sampleIds != null ? sampleIds : List.of(),
                    geneIds,
                    altTypes,
                    projection),
        DiscreteCopyNumberDataMapper.INSTANCE::toDto,
        null);
  }

  @GetMapping(
      value = "/molecular-profiles/{molecularProfileId}/molecular-data",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> getMolecularDataInProfile(
      @PathVariable String molecularProfileId,
      @RequestParam(required = false) String sampleListId,
      @RequestParam(required = false) Integer entrezGeneId,
      @RequestParam(defaultValue = "SUMMARY") String projection) {
    MutationFilter filter =
        new MutationFilter(sampleListId, null, entrezGeneId != null ? List.of(entrezGeneId) : null);
    return fetchMolecularDataInProfile(molecularProfileId, filter, projection);
  }

  @PostMapping(
      value = "/molecular-profiles/{molecularProfileId}/molecular-data/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchMolecularDataInProfile(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) MutationFilter filter,
      @RequestParam(defaultValue = "SUMMARY") String projection) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                gp.stable_id AS molecular_profile_id,
                s.stable_id AS sample_id,
                p.stable_id AS patient_id,
                cs.cancer_study_identifier AS study_id,
                ga.entrez_gene_id,
                ga.alteration_value AS value
            FROM genetic_alteration ga
            INNER JOIN genetic_profile gp ON ga.genetic_profile_id = gp.genetic_profile_id
            INNER JOIN sample s ON ga.sample_id = s.internal_id
            INNER JOIN patient p ON s.patient_id = p.internal_id
            INNER JOIN cancer_study cs ON p.cancer_study_id = cs.cancer_study_id
            WHERE gp.stable_id = :profileId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("profileId", molecularProfileId);
    if (filter != null && filter.entrezGeneIds() != null && !filter.entrezGeneIds().isEmpty()) {
      sql.append(" AND ga.entrez_gene_id IN (:geneIds)");
      params.put("geneIds", filter.entrezGeneIds());
    }
    if (filter != null && filter.sampleIds() != null && !filter.sampleIds().isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", filter.sampleIds());
    }
    sql.append(" LIMIT 10000");
    try {
      List<Map<String, Object>> list =
          jdbcClient
              .sql(sql.toString())
              .params(params)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("molecularProfileId", rs.getString("molecular_profile_id"));
                    m.put("sampleId", rs.getString("sample_id"));
                    m.put("patientId", rs.getString("patient_id"));
                    m.put("studyId", rs.getString("study_id"));
                    m.put("entrezGeneId", rs.getInt("entrez_gene_id"));
                    m.put("value", rs.getObject("value"));
                    return m;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/molecular-data/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchMolecularDataMultiProfile(
      @RequestBody(required = false) MutationMultipleStudyFilter filter,
      @RequestParam(defaultValue = "SUMMARY") String projection) {
    if (filter == null
        || (!filter.hasMolecularProfileIds()
            && (filter.sampleMolecularIdentifiers() == null
                || filter.sampleMolecularIdentifiers().isEmpty()))) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    List<String> profileIds =
        filter.hasMolecularProfileIds()
            ? filter.molecularProfileIds()
            : filter.sampleMolecularIdentifiers().stream()
                .map(SampleMolecularIdentifier::molecularProfileId)
                .distinct()
                .toList();
    if (profileIds.size() == 1) {
      List<String> sampleIds =
          filter.sampleMolecularIdentifiers() != null
              ? filter.sampleMolecularIdentifiers().stream()
                  .map(SampleMolecularIdentifier::sampleId)
                  .toList()
              : null;
      return fetchMolecularDataInProfile(
          profileIds.get(0),
          new MutationFilter(null, sampleIds, filter.entrezGeneIds()),
          projection);
    }
    return ResponseEntity.ok(Collections.emptyList());
  }

  public record VariantCountIdentifier(Integer entrezGeneId, String keyword) {}

  public record VariantCountDTO(
      String molecularProfileId,
      Integer entrezGeneId,
      String keyword,
      long numberOfSamples,
      long numberOfSamplesWithMutationInGene,
      long numberOfSamplesWithKeyword) {}

  @PostMapping(
      value = "/molecular-profiles/{molecularProfileId}/variant-counts/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<VariantCountDTO>> fetchVariantCounts(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) List<VariantCountIdentifier> variants) {
    if (variants == null || variants.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    List<Integer> geneIds =
        variants.stream()
            .map(VariantCountIdentifier::entrezGeneId)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();
    if (geneIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    List<String> keywords =
        variants.stream()
            .map(VariantCountIdentifier::keyword)
            .filter(k -> k != null && !k.isBlank())
            .distinct()
            .toList();

    try {
      long totalSamples =
          jdbcClient
              .sql(
                  """
                  SELECT COUNT(DISTINCT sp.sample_id)
                  FROM sample_profile sp
                  INNER JOIN genetic_profile gp ON sp.genetic_profile_id = gp.genetic_profile_id
                  WHERE gp.stable_id = :profileId
                  """)
              .param("profileId", molecularProfileId)
              .query((rs, rowNum) -> rs.getLong(1))
              .single();

      Map<Integer, Long> geneCounts = new LinkedHashMap<>();
      jdbcClient
          .sql(
              """
                  SELECT m.entrez_gene_id, COUNT(DISTINCT m.sample_id) AS cnt
                  FROM mutation m
                  INNER JOIN genetic_profile gp ON m.genetic_profile_id = gp.genetic_profile_id
                  WHERE gp.stable_id = :profileId
                    AND m.entrez_gene_id IN (:geneIds)
                  GROUP BY m.entrez_gene_id
                  """)
          .param("profileId", molecularProfileId)
          .param("geneIds", geneIds)
          .query(
              (rs, rowNum) -> {
                geneCounts.put(rs.getInt(1), rs.getLong(2));
                return null;
              })
          .list();

      Map<String, Long> keywordCounts = new LinkedHashMap<>();
      if (!keywords.isEmpty()) {
        jdbcClient
            .sql(
                """
                    SELECT m.entrez_gene_id, me.keyword, COUNT(DISTINCT m.sample_id) AS cnt
                    FROM mutation m
                    INNER JOIN mutation_event me ON m.mutation_event_id = me.mutation_event_id
                    INNER JOIN genetic_profile gp ON m.genetic_profile_id = gp.genetic_profile_id
                    WHERE gp.stable_id = :profileId
                      AND m.entrez_gene_id IN (:geneIds)
                      AND me.keyword IN (:keywords)
                    GROUP BY m.entrez_gene_id, me.keyword
                    """)
            .param("profileId", molecularProfileId)
            .param("geneIds", geneIds)
            .param("keywords", keywords)
            .query(
                (rs, rowNum) -> {
                  keywordCounts.put(rs.getInt(1) + "\u0000" + rs.getString(2), rs.getLong(3));
                  return null;
                })
            .list();
      }

      List<VariantCountDTO> result = new java.util.ArrayList<>();
      for (VariantCountIdentifier v : variants) {
        if (v.entrezGeneId() == null) {
          continue;
        }
        long geneCnt = geneCounts.getOrDefault(v.entrezGeneId(), 0L);
        long kwCnt =
            v.keyword() != null
                ? keywordCounts.getOrDefault(v.entrezGeneId() + "\u0000" + v.keyword(), 0L)
                : 0L;
        if (geneCnt > 0 || kwCnt > 0) {
          result.add(
              new VariantCountDTO(
                  molecularProfileId, v.entrezGeneId(), v.keyword(), totalSamples, geneCnt, kwCnt));
        }
      }
      return ResponseEntity.ok(result);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }
}
