package org.cbioportal.application.rest.vcolumnstore;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.GeneMapper;
import org.cbioportal.application.rest.mapper.GenePanelMapper;
import org.cbioportal.application.rest.response.GenesetDTO;
import org.cbioportal.application.rest.response.GenesetVersionDTO;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.GenePanelData;
import org.cbioportal.domain.gene.repository.GenePanelRepository;
import org.cbioportal.domain.gene.repository.GeneRepository;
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

@RestController
@RequestMapping("/api")
public class ColumnStoreGeneController {

  private final JdbcClient jdbcClient;
  private final GeneRepository geneRepository;
  private final GenePanelRepository genePanelRepository;

  public ColumnStoreGeneController(
      JdbcClient jdbcClient,
      GeneRepository geneRepository,
      GenePanelRepository genePanelRepository) {
    this.jdbcClient = jdbcClient;
    this.geneRepository = geneRepository;
    this.genePanelRepository = genePanelRepository;
  }

  public record GeneDTO(
      Integer entrezGeneId,
      String hugoGeneSymbol,
      String type,
      Integer geneticEntityId,
      String cytoband,
      Integer length) {}

  public record GenePanelDTO(
      String genePanelId, String description, List<GenePanelToGeneDTO> genes) {}

  public record GenePanelToGeneDTO(Integer entrezGeneId, String hugoGeneSymbol) {}

  @GetMapping(value = "/genes", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GeneDTO>> getAllGenes(
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String alias,
      @RequestParam(defaultValue = "0") int pageNumber,
      @RequestParam(defaultValue = "10000000") int pageSize) {

    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                entrez_gene_id,
                hugo_gene_symbol,
                type,
                genetic_entity_id,
                cytoband,
                length
            FROM gene
            WHERE 1=1
            """);

    if (keyword != null && !keyword.isBlank()) {
      sql.append(" AND hugo_gene_symbol LIKE :keyword");
    }
    sql.append(" ORDER BY entrez_gene_id ASC LIMIT :limit OFFSET :offset");

    try {
      var spec =
          jdbcClient
              .sql(sql.toString())
              .param("limit", pageSize)
              .param("offset", pageNumber * pageSize);

      if (keyword != null && !keyword.isBlank()) {
        spec.param("keyword", "%" + keyword + "%");
      }

      List<GeneDTO> genes =
          spec.query(
                  (rs, rowNum) ->
                      new GeneDTO(
                          rs.getObject("entrez_gene_id", Integer.class),
                          rs.getString("hugo_gene_symbol"),
                          rs.getString("type"),
                          rs.getObject("genetic_entity_id", Integer.class),
                          rs.getString("cytoband"),
                          rs.getObject("length", Integer.class)))
              .list();

      return ResponseEntity.ok(genes);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/genes/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GeneDTO>> fetchGenes(
      @RequestBody(required = false) List<String> geneIds,
      @RequestParam(defaultValue = "ENTREZ_GENE_ID") String geneIdType) {

    if (geneIds == null || geneIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }

    boolean isHugo = "HUGO_GENE_SYMBOL".equalsIgnoreCase(geneIdType);
    String column = isHugo ? "hugo_gene_symbol" : "entrez_gene_id";

    String sql =
        String.format(
            """
            SELECT
                entrez_gene_id,
                hugo_gene_symbol,
                type,
                genetic_entity_id,
                cytoband,
                length
            FROM gene
            WHERE %s IN (:geneIds)
            """,
            column);

    try {
      List<GeneDTO> genes =
          jdbcClient
              .sql(sql)
              .param("geneIds", geneIds)
              .query(
                  (rs, rowNum) ->
                      new GeneDTO(
                          rs.getObject("entrez_gene_id", Integer.class),
                          rs.getString("hugo_gene_symbol"),
                          rs.getString("type"),
                          rs.getObject("genetic_entity_id", Integer.class),
                          rs.getString("cytoband"),
                          rs.getObject("length", Integer.class)))
              .list();

      return ResponseEntity.ok(genes);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/genes/{geneId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<org.cbioportal.application.rest.response.GeneDTO> getGene(
      @PathVariable String geneId) {
    if (geneId.matches("\\d+")) {
      return geneRepository
          .getGeneByEntrezGeneId(Integer.parseInt(geneId))
          .map(GeneMapper.INSTANCE::toGeneDTO)
          .map(ResponseEntity::ok)
          .orElseGet(() -> ResponseEntity.notFound().build());
    }
    List<Gene> genes = geneRepository.getGenesByHugoGeneSymbol(geneId);
    if (genes.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(GeneMapper.INSTANCE.toGeneDTO(genes.get(0)));
  }

  @GetMapping(value = "/genes/{geneId}/aliases", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> getAliasesOfGene(@PathVariable String geneId) {
    if (geneId.matches("\\d+")) {
      return ResponseEntity.ok(
          geneRepository.getAliasesOfGeneByEntrezGeneId(Integer.parseInt(geneId)));
    }
    return ResponseEntity.ok(geneRepository.getAliasesOfGeneByHugoGeneSymbol(geneId));
  }

  @GetMapping(
      value = {"/gene-panels", "/gene-panels/"},
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<org.cbioportal.application.rest.response.GenePanelDTO>>
      getAllGenePanels(
          @RequestParam(defaultValue = "SUMMARY") ProjectionType projection,
          @RequestParam(defaultValue = "10000000") int pageSize,
          @RequestParam(defaultValue = "0") int pageNumber,
          @RequestParam(required = false) String sortBy,
          @RequestParam(defaultValue = "ASC") String direction) {
    return ResponseEntity.ok(
        GenePanelMapper.INSTANCE.toDtos(
            genePanelRepository.getAllGenePanels(
                projection, pageSize, pageNumber, sortBy, direction)));
  }

  @PostMapping(
      value = "/gene-panels/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenePanelDTO>> fetchGenePanels(
      @RequestBody(required = false) List<String> genePanelIds) {
    if (genePanelIds == null || genePanelIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    String sql =
        "SELECT gene_panel_id, description FROM gene_panel WHERE gene_panel_id IN (:panelIds)";
    try {
      List<GenePanelDTO> panels =
          jdbcClient
              .sql(sql)
              .param("panelIds", genePanelIds)
              .query(
                  (rs, rowNum) ->
                      new GenePanelDTO(
                          rs.getString("gene_panel_id"),
                          rs.getString("description"),
                          Collections.emptyList()))
              .list();
      return ResponseEntity.ok(panels);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/gene-panels/{genePanelId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GenePanelDTO> getGenePanel(@PathVariable String genePanelId) {
    String sql =
        "SELECT gene_panel_id, description FROM gene_panel WHERE gene_panel_id = :panelId LIMIT 1";
    try {
      return jdbcClient
          .sql(sql)
          .param("panelId", genePanelId)
          .query(
              (rs, rowNum) ->
                  new GenePanelDTO(
                      rs.getString("gene_panel_id"),
                      rs.getString("description"),
                      Collections.emptyList()))
          .optional()
          .map(ResponseEntity::ok)
          .orElseGet(() -> ResponseEntity.notFound().build());
    } catch (Exception e) {
      return ResponseEntity.notFound().build();
    }
  }

  public record GenePanelDataFilter(String sampleListId, List<String> sampleIds) {}

  public record SampleMolecularIdentifierGroup(
      String molecularProfileId, String sampleId, List<String> sampleIds) {
    public SampleMolecularIdentifierGroup(String molecularProfileId, List<String> sampleIds) {
      this(molecularProfileId, null, sampleIds);
    }
  }

  public record GenePanelDataMultipleStudyFilter(
      List<SampleMolecularIdentifierGroup> sampleMolecularIdentifiers,
      List<String> molecularProfileIds) {}

  @com.fasterxml.jackson.annotation.JsonInclude(
      com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  public record GenePanelDataDTO(
      String uniqueSampleKey,
      String uniquePatientKey,
      String molecularProfileId,
      String sampleId,
      String patientId,
      String studyId,
      String genePanelId,
      Boolean profiled) {}

  private static GenePanelDataDTO toGenePanelDataDTO(GenePanelData d) {
    String uniqueSampleKey =
        d.sampleId() != null && d.studyId() != null
            ? java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                    (d.sampleId() + ":" + d.studyId())
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8))
            : null;
    String uniquePatientKey =
        d.patientId() != null && d.studyId() != null
            ? java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                    (d.patientId() + ":" + d.studyId())
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8))
            : null;
    return new GenePanelDataDTO(
        uniqueSampleKey,
        uniquePatientKey,
        d.molecularProfileId(),
        d.sampleId(),
        d.patientId(),
        d.studyId(),
        d.genePanelId(),
        d.profiled());
  }

  @PostMapping(
      value = "/gene-panel-data/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenePanelDataDTO>> fetchGenePanelData(
      @RequestBody(required = false) GenePanelDataMultipleStudyFilter request) {
    if (request == null) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    if (request.molecularProfileIds() != null && !request.molecularProfileIds().isEmpty()) {
      try (var stream =
          genePanelRepository.streamGenePanelDataByMolecularProfileIds(
              request.molecularProfileIds())) {
        return ResponseEntity.ok(
            stream.map(ColumnStoreGeneController::toGenePanelDataDTO).toList());
      }
    }
    if (request.sampleMolecularIdentifiers() != null
        && !request.sampleMolecularIdentifiers().isEmpty()) {
      Map<String, List<String>> sampleIdsByProfile = new java.util.LinkedHashMap<>();
      for (SampleMolecularIdentifierGroup group : request.sampleMolecularIdentifiers()) {
        if (group.molecularProfileId() == null) {
          continue;
        }
        List<String> bucket =
            sampleIdsByProfile.computeIfAbsent(
                group.molecularProfileId(), k -> new java.util.ArrayList<>());
        if (group.sampleId() != null && !group.sampleId().isBlank()) {
          bucket.add(group.sampleId());
        }
        if (group.sampleIds() != null && !group.sampleIds().isEmpty()) {
          bucket.addAll(group.sampleIds());
        }
      }
      List<GenePanelDataDTO> results = new java.util.ArrayList<>();
      for (Map.Entry<String, List<String>> entry : sampleIdsByProfile.entrySet()) {
        if (!entry.getValue().isEmpty()) {
          genePanelRepository
              .getGenePanelDataBySampleIds(
                  entry.getKey(), entry.getValue().stream().distinct().toList())
              .stream()
              .map(ColumnStoreGeneController::toGenePanelDataDTO)
              .forEach(results::add);
        }
      }
      return ResponseEntity.ok(results);
    }
    return ResponseEntity.ok(Collections.emptyList());
  }

  @PostMapping(
      value = "/molecular-profiles/{molecularProfileId}/gene-panel-data/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenePanelDataDTO>> fetchGenePanelDataInProfile(
      @PathVariable String molecularProfileId,
      @RequestBody(required = false) GenePanelDataFilter filter) {
    if (filter == null) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    if (filter.sampleListId() != null && !filter.sampleListId().isBlank()) {
      return ResponseEntity.ok(
          genePanelRepository
              .getGenePanelDataBySampleListId(molecularProfileId, filter.sampleListId())
              .stream()
              .map(ColumnStoreGeneController::toGenePanelDataDTO)
              .toList());
    }
    if (filter.sampleIds() != null && !filter.sampleIds().isEmpty()) {
      return ResponseEntity.ok(
          genePanelRepository
              .getGenePanelDataBySampleIds(molecularProfileId, filter.sampleIds())
              .stream()
              .map(ColumnStoreGeneController::toGenePanelDataDTO)
              .toList());
    }
    return ResponseEntity.ok(Collections.emptyList());
  }

  @GetMapping(value = "/genesets", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenesetDTO>> getAllGenesets(
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "SUMMARY") String projection) {
    String sql =
        """
        SELECT
            id,
            name,
            desc_text,
            ref_link
        FROM geneset
        ORDER BY id ASC
        """;
    try {
      List<GenesetDTO> genesets =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) ->
                      new GenesetDTO(
                          rs.getObject("id", Long.class),
                          rs.getString("name"),
                          rs.getString("desc_text"),
                          null,
                          null,
                          rs.getString("ref_link")))
              .list();
      return ResponseEntity.ok(genesets);
    } catch (Exception e) {
      // If geneset tables haven't been loaded into ClickHouse yet, an empty array
      // cleanly tells validateData.py that 0 MSigDB genesets are registered.
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/genesets/{genesetId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GenesetDTO> getGeneset(@PathVariable String genesetId) {
    String sql =
        """
        SELECT id, name, desc_text, ref_link
        FROM geneset
        WHERE name = :genesetId OR toString(id) = :genesetId
        LIMIT 1
        """;
    try {
      return jdbcClient
          .sql(sql)
          .param("genesetId", genesetId)
          .query(
              (rs, rowNum) ->
                  new GenesetDTO(
                      rs.getObject("id", Long.class),
                      rs.getString("name"),
                      rs.getString("desc_text"),
                      null,
                      null,
                      rs.getString("ref_link")))
          .optional()
          .map(ResponseEntity::ok)
          .orElseGet(() -> ResponseEntity.notFound().build());
    } catch (Exception e) {
      return ResponseEntity.notFound().build();
    }
  }

  @PostMapping(
      value = "/genesets/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenesetDTO>> fetchGenesets(
      @RequestBody(required = false) List<String> genesetIds) {
    if (genesetIds == null || genesetIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    String sql =
        """
        SELECT id, name, desc_text, ref_link
        FROM geneset
        WHERE name IN (:ids)
        """;
    try {
      List<GenesetDTO> genesets =
          jdbcClient
              .sql(sql)
              .param("ids", genesetIds)
              .query(
                  (rs, rowNum) ->
                      new GenesetDTO(
                          rs.getObject("id", Long.class),
                          rs.getString("name"),
                          rs.getString("desc_text"),
                          null,
                          null,
                          rs.getString("ref_link")))
              .list();
      return ResponseEntity.ok(genesets);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/genesets/version", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GenesetVersionDTO>> getGenesetVersions() {
    String sql =
        """
        SELECT
            external_data_source_name,
            external_data_source_version,
            external_data_source_desc,
            external_data_source_url
        FROM external_data_source
        """;
    try {
      List<GenesetVersionDTO> versions =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) ->
                      new GenesetVersionDTO(
                          rs.getString("external_data_source_name"),
                          rs.getString("external_data_source_version"),
                          rs.getString("external_data_source_desc"),
                          rs.getString("external_data_source_url")))
              .list();
      return ResponseEntity.ok(versions);
    } catch (Exception e) {
      // Valid empty state when MSigDB/external_data_source has not been seeded
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/geneset-hierarchy", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List> getGenesetHierarchy() {
    String sql =
        """
        SELECT
            node_id,
            node_name,
            parent_id
        FROM geneset_hierarchy_node
        ORDER BY node_id ASC
        """;
    try {
      List nodes =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> node = new LinkedHashMap<>();
                    node.put("nodeId", rs.getObject("node_id", Long.class));
                    node.put("nodeName", rs.getString("node_name"));
                    node.put("parentId", rs.getObject("parent_id", Long.class));
                    return node;
                  })
              .list();
      return ResponseEntity.ok(nodes);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }
}
