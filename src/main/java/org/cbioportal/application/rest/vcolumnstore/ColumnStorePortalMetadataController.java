package org.cbioportal.application.rest.vcolumnstore;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.application.rest.mapper.CopyNumberSegMapper;
import org.cbioportal.application.rest.response.CopyNumberSegDTO;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.genomic.cna.repository.CnaRepository;
import org.springframework.beans.factory.annotation.Value;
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
public class ColumnStorePortalMetadataController {

  private final JdbcClient jdbcClient;
  private final CnaRepository cnaRepository;
  private final String portalVersion;
  private final String gitBranch;
  private final String gitCommitId;
  private final String gitCommitIdAbbrev;
  private final String gitCommitIdDescribe;
  private final String gitCommitIdDescribeShort;
  private final String gitCommitMessageFull;
  private final String gitCommitMessageShort;
  private final String gitCommitUserEmail;
  private final String gitCommitUserName;
  private final boolean gitDirty;

  public ColumnStorePortalMetadataController(
      JdbcClient jdbcClient,
      CnaRepository cnaRepository,
      @Value("${project.version:7.2.5-dirty}") String portalVersion,
      @Value("${git.branch:HEAD}") String gitBranch,
      @Value("${git.commit.id:ecd89f26bdda801a682b15af0de7890065788007}") String gitCommitId,
      @Value("${git.commit.id.abbrev:ecd89f2}") String gitCommitIdAbbrev,
      @Value("${git.commit.id.describe:v7.2.5-dirty}") String gitCommitIdDescribe,
      @Value("${git.commit.id.describe-short:v7.2.5}") String gitCommitIdDescribeShort,
      @Value("${git.commit.message.full:}") String gitCommitMessageFull,
      @Value("${git.commit.message.short:}") String gitCommitMessageShort,
      @Value("${git.commit.user.email:}") String gitCommitUserEmail,
      @Value("${git.commit.user.name:}") String gitCommitUserName,
      @Value("${git.dirty:false}") boolean gitDirty) {
    this.jdbcClient = jdbcClient;
    this.cnaRepository = cnaRepository;
    this.portalVersion = portalVersion;
    this.gitBranch = gitBranch;
    this.gitCommitId = gitCommitId;
    this.gitCommitIdAbbrev = gitCommitIdAbbrev;
    this.gitCommitIdDescribe = gitCommitIdDescribe;
    this.gitCommitIdDescribeShort = gitCommitIdDescribeShort;
    this.gitCommitMessageFull = gitCommitMessageFull;
    this.gitCommitMessageShort = gitCommitMessageShort;
    this.gitCommitUserEmail = gitCommitUserEmail;
    this.gitCommitUserName = gitCommitUserName;
    this.gitDirty = gitDirty;
  }

  public record TypeOfCancerDTO(
      String cancerTypeId, String name, String dedicatedColor, String shortName, String parent) {}

  public record CancerStudyTagsDTO(
      Integer cancerStudyId, String studyId, @JsonRawValue String tags) {}

  @GetMapping(value = "/cancer-types", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<TypeOfCancerDTO>> getAllCancerTypes(
      @RequestParam(defaultValue = "SUMMARY") String projection) {
    String sql =
        """
        SELECT
            type_of_cancer_id,
            name,
            dedicated_color,
            short_name,
            parent
        FROM type_of_cancer
        ORDER BY type_of_cancer_id ASC
        """;
    try {
      List<TypeOfCancerDTO> result =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) ->
                      new TypeOfCancerDTO(
                          rs.getString("type_of_cancer_id"),
                          rs.getString("name"),
                          rs.getString("dedicated_color"),
                          rs.getString("short_name"),
                          rs.getString("parent")))
              .list();
      return ResponseEntity.ok(result);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @GetMapping(value = "/cancer-types/{cancerTypeId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TypeOfCancerDTO> getCancerType(@PathVariable String cancerTypeId) {
    String sql =
        """
        SELECT
            type_of_cancer_id,
            name,
            dedicated_color,
            short_name,
            parent
        FROM type_of_cancer
        WHERE type_of_cancer_id = :id
        LIMIT 1
        """;
    try {
      return jdbcClient
          .sql(sql)
          .param("id", cancerTypeId)
          .query(
              (rs, rowNum) ->
                  new TypeOfCancerDTO(
                      rs.getString("type_of_cancer_id"),
                      rs.getString("name"),
                      rs.getString("dedicated_color"),
                      rs.getString("short_name"),
                      rs.getString("parent")))
          .optional()
          .map(ResponseEntity::ok)
          .orElseGet(() -> ResponseEntity.notFound().build());
    } catch (Exception e) {
      return ResponseEntity.notFound().build();
    }
  }

  @GetMapping(value = "/info", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity getInfo() {
    String dbVersion = "2.13.0";
    try {
      dbVersion =
          jdbcClient
              .sql("SELECT db_version FROM info LIMIT 1")
              .query(String.class)
              .optional()
              .orElse("2.13.0");
    } catch (Exception ignored) {
    }

    Map<String, Object> info = new LinkedHashMap<>();
    info.put("portalVersion", portalVersion);
    info.put("dbVersion", dbVersion);
    info.put("gitBranch", gitBranch);
    info.put("gitCommitId", gitCommitId);
    info.put("gitCommitIdAbbrev", gitCommitIdAbbrev);
    info.put("gitCommitIdDescribe", gitCommitIdDescribe);
    info.put("gitCommitIdDescribeShort", gitCommitIdDescribeShort);
    info.put("gitCommitMessageFull", gitCommitMessageFull);
    info.put("gitCommitMessageShort", gitCommitMessageShort);
    info.put("gitCommitMessageUserEmail", gitCommitUserEmail);
    info.put("gitCommitMessageUserName", gitCommitUserName);
    info.put("geneTableVersion", "v1.0");
    info.put("genesetVersion", "v1.0");
    info.put("goRewriteVersion", "");
    info.put("goRewriteJavaParityCommit", "");
    info.put("gitDirty", gitDirty);
    return ResponseEntity.ok(info);
  }

  @GetMapping(value = "/public_virtual_studies", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Object>> getPublicVirtualStudies() {
    return ResponseEntity.ok(Collections.emptyList());
  }

  @GetMapping(value = "/resource-definitions", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> getAllResourceDefinitions() {
    String sql =
        """
        SELECT
            rd.resource_id,
            cs.cancer_study_identifier AS study_id,
            rd.display_name,
            rd.description,
            rd.resource_type,
            rd.open_by_default,
            rd.priority,
            rd.custom_metadata
        FROM resource_definition rd
        INNER JOIN cancer_study cs ON rd.cancer_study_id = cs.cancer_study_id
        LIMIT 1000
        """;
    try {
      List<Map<String, Object>> list =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("resourceId", rs.getString("resource_id"));
                    m.put("studyId", rs.getString("study_id"));
                    m.put("displayName", rs.getString("display_name"));
                    m.put("description", rs.getString("description"));
                    m.put("resourceType", rs.getString("resource_type"));
                    m.put("openByDefault", rs.getBoolean("open_by_default"));
                    m.put("priority", rs.getInt("priority"));
                    m.put("customMetadata", rs.getString("custom_metadata"));
                    return m;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/resource-definitions/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchResourceDefinitions(
      @RequestBody(required = false) List<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    String sql =
        """
        SELECT
            rd.resource_id,
            cs.cancer_study_identifier AS study_id,
            rd.display_name,
            rd.description,
            rd.resource_type,
            rd.open_by_default,
            rd.priority,
            rd.custom_metadata
        FROM resource_definition rd
        INNER JOIN cancer_study cs ON rd.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier IN (:studyIds)
        """;
    try {
      List<Map<String, Object>> list =
          jdbcClient
              .sql(sql)
              .param("studyIds", studyIds)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("resourceId", rs.getString("resource_id"));
                    m.put("studyId", rs.getString("study_id"));
                    m.put("displayName", rs.getString("display_name"));
                    m.put("description", rs.getString("description"));
                    m.put("resourceType", rs.getString("resource_type"));
                    m.put("openByDefault", rs.getBoolean("open_by_default"));
                    m.put("priority", rs.getInt("priority"));
                    m.put("customMetadata", rs.getString("custom_metadata"));
                    return m;
                  })
              .list();
      return ResponseEntity.ok(list);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/custom-driver-annotation-report/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchCustomDriverAnnotationReport(
      @RequestBody(required = false) List<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    String sql =
        """
        SELECT
            cs.cancer_study_identifier AS study_id,
            gp.stable_id AS molecular_profile_id,
            ada.driver_filter,
            ada.driver_filter_annotation,
            ada.driver_tiers_filter,
            ada.driver_tiers_filter_annotation,
            COUNT(*) AS count
        FROM alteration_driver_annotation ada
        INNER JOIN genetic_profile gp ON ada.genetic_profile_id = gp.genetic_profile_id
        INNER JOIN cancer_study cs ON gp.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier IN (:studyIds)
        GROUP BY cs.cancer_study_identifier, gp.stable_id, ada.driver_filter, ada.driver_filter_annotation,
                 ada.driver_tiers_filter, ada.driver_tiers_filter_annotation
        """;
    List<Map<String, Object>> list =
        jdbcClient
            .sql(sql)
            .param("studyIds", studyIds)
            .query(
                (rs, rowNum) -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("studyId", rs.getString("study_id"));
                  m.put("molecularProfileId", rs.getString("molecular_profile_id"));
                  m.put("driverFilter", rs.getString("driver_filter"));
                  m.put("driverFilterAnnotation", rs.getString("driver_filter_annotation"));
                  m.put("driverTiersFilter", rs.getString("driver_tiers_filter"));
                  m.put(
                      "driverTiersFilterAnnotation",
                      rs.getString("driver_tiers_filter_annotation"));
                  m.put("count", rs.getLong("count"));
                  return m;
                })
            .list();
    return ResponseEntity.ok(list);
  }

  public record ClinicalAttributeCountFilter(List<String> studyIds) {}

  @PostMapping(
      value = "/clinical-attributes/counts/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchClinicalAttributeCounts(
      @RequestBody(required = false) ClinicalAttributeCountFilter request) {
    if (request == null || request.studyIds() == null || request.studyIds().isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    String sql =
        """
        SELECT
            attribute_name AS clinical_attribute_id,
            COUNT(*) AS count
        FROM clinical_data_derived
        WHERE cancer_study_identifier IN (:studyIds)
          AND attribute_value IS NOT NULL
          AND attribute_value != ''
        GROUP BY attribute_name
        """;
    List<Map<String, Object>> result =
        jdbcClient
            .sql(sql)
            .param("studyIds", request.studyIds())
            .query(
                (rs, rowNum) -> {
                  Map<String, Object> map = new LinkedHashMap<>();
                  map.put("clinicalAttributeId", rs.getString("clinical_attribute_id"));
                  map.put("count", rs.getLong("count"));
                  return map;
                })
            .list();
    return ResponseEntity.ok(result);
  }

  @PostMapping(
      value = "/clinical-data-bin-counts/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Map<String, Object>>> fetchClinicalDataBinCounts(
      @RequestBody(required = false)
          org.cbioportal.domain.studyview.ClinicalDataBinCountFilter request,
      @RequestParam(required = false) String dataBinMethod) {
    if (request == null
        || request.studyViewFilter() == null
        || request.studyViewFilter().studyIds() == null
        || request.studyViewFilter().studyIds().isEmpty()
        || request.attributes() == null
        || request.attributes().isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    List<String> studyIds = request.studyViewFilter().studyIds();
    List<Map<String, Object>> results = new java.util.ArrayList<>();
    for (var attrFilter : request.attributes()) {
      String attrId = attrFilter.attributeId();
      if (attrId == null || attrId.isBlank()) {
        continue;
      }
      String statsSql =
          """
          SELECT
              min(v) AS min_val,
              max(v) AS max_val,
              quantileExact(0.25)(v) AS q1,
              quantileExact(0.75)(v) AS q3,
              count() AS cnt
          FROM (
              SELECT toFloat64OrNull(attribute_value) AS v
              FROM clinical_data_derived
              WHERE cancer_study_identifier IN (:studyIds)
                AND attribute_name = :attrId
                AND toFloat64OrNull(attribute_value) IS NOT NULL
          )
          """;
      var stats =
          jdbcClient
              .sql(statsSql)
              .param("studyIds", studyIds)
              .param("attrId", attrId)
              .query(
                  (rs, rowNum) ->
                      new double[] {
                        rs.getDouble("min_val"),
                        rs.getDouble("max_val"),
                        rs.getDouble("q1"),
                        rs.getDouble("q3"),
                        rs.getLong("cnt")
                      })
              .single();
      if (stats[4] == 0) {
        continue;
      }
      double minVal = stats[0];
      double maxVal = stats[1];
      double q1 = stats[2];
      double q3 = stats[3];
      double iqr = q3 - q1;
      double lowerFence = iqr > 0 ? Math.max(minVal, q1 - 1.5 * iqr) : minVal;
      double upperFence = iqr > 0 ? Math.min(maxVal, q3 + 1.5 * iqr) : maxVal;
      double range = upperFence - lowerFence;
      double step = niceBinStep(range <= 0 ? (maxVal - minVal) : range, 14);
      double firstEdge = Math.floor(lowerFence / step) * step;
      if (firstEdge <= lowerFence) {
        firstEdge += step;
      }
      double lastEdge = Math.ceil(upperFence / step) * step;
      int numMidBins = Math.max(1, (int) Math.round((lastEdge - firstEdge) / step));
      boolean hasUpperTail = maxVal > lastEdge;

      String binSql =
          """
          SELECT
              multiIf(
                  v <= :firstEdge, -1,
                  :hasUpperTail AND v > :lastEdge, :numMidBins,
                  least(:numMidBins - 1, toInt64(floor((v - :firstEdge) / :step)))
              ) AS bin_idx,
              count() AS cnt
          FROM (
              SELECT toFloat64OrNull(attribute_value) AS v
              FROM clinical_data_derived
              WHERE cancer_study_identifier IN (:studyIds)
                AND attribute_name = :attrId
                AND toFloat64OrNull(attribute_value) IS NOT NULL
          )
          GROUP BY bin_idx
          ORDER BY bin_idx ASC
          """;
      Map<Long, Long> countsByIdx = new LinkedHashMap<>();
      jdbcClient
          .sql(binSql)
          .param("studyIds", studyIds)
          .param("attrId", attrId)
          .param("firstEdge", firstEdge)
          .param("lastEdge", lastEdge)
          .param("step", step)
          .param("numMidBins", numMidBins)
          .param("hasUpperTail", hasUpperTail)
          .query(
              (rs, rowNum) -> {
                countsByIdx.put(rs.getLong("bin_idx"), rs.getLong("cnt"));
                return null;
              })
          .list();

      // Lower tail bin (<= firstEdge)
      long lowerCnt = countsByIdx.getOrDefault(-1L, 0L);
      if (lowerCnt > 0) {
        Map<String, Object> lowBin = new LinkedHashMap<>();
        lowBin.put("specialValue", "<=");
        lowBin.put("end", roundBinEdge(firstEdge));
        lowBin.put("count", lowerCnt);
        lowBin.put("attributeId", attrId);
        results.add(lowBin);
      }
      // Intermediate bins (including 0-count bins for uniform axis spacing)
      for (int i = 0; i < numMidBins; i++) {
        double start = roundBinEdge(firstEdge + i * step);
        double end = roundBinEdge(firstEdge + (i + 1) * step);
        Map<String, Object> bin = new LinkedHashMap<>();
        bin.put("start", start);
        bin.put("end", end);
        bin.put("count", countsByIdx.getOrDefault((long) i, 0L));
        bin.put("attributeId", attrId);
        results.add(bin);
      }
      // Upper tail bin (> lastEdge)
      if (hasUpperTail) {
        Map<String, Object> highBin = new LinkedHashMap<>();
        highBin.put("specialValue", ">");
        highBin.put("start", roundBinEdge(lastEdge));
        highBin.put("count", countsByIdx.getOrDefault((long) numMidBins, 0L));
        highBin.put("attributeId", attrId);
        results.add(highBin);
      }
    }
    return ResponseEntity.ok(results);
  }

  private static double niceBinStep(double range, int targetBins) {
    if (range <= 0) {
      return 1.0;
    }
    double raw = range / targetBins;
    double mag = Math.pow(10, Math.floor(Math.log10(raw)));
    double norm = raw / mag;
    double nice = norm <= 1.5 ? 1.0 : (norm <= 3.0 ? 2.0 : (norm <= 7.0 ? 5.0 : 10.0));
    return nice * mag;
  }

  private static double roundBinEdge(double val) {
    return Math.round(val * 1_000_000.0) / 1_000_000.0;
  }

  @GetMapping(
      value = "/studies/{studyId}/samples/{sampleId}/copy-number-segments",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<CopyNumberSegDTO>> getCopyNumberSegmentsInSample(
      @PathVariable String studyId,
      @PathVariable String sampleId,
      @RequestParam(required = false) String chromosome,
      @RequestParam(defaultValue = "10000000") int pageSize,
      @RequestParam(defaultValue = "0") int pageNumber,
      @RequestParam(required = false) String sortBy,
      @RequestParam(defaultValue = "ASC") String direction) {
    try (var stream =
        cnaRepository.streamCopyNumberSegments(
            List.of(new SampleIdentifier(sampleId, studyId)),
            chromosome,
            pageSize,
            pageNumber,
            sortBy,
            direction)) {
      return ResponseEntity.ok(stream.map(CopyNumberSegMapper.INSTANCE::toDto).toList());
    }
  }

  @PostMapping(
      value = "/copy-number-segments/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List> fetchCopyNumberSegments(
      @RequestBody(required = false) Object request) {
    String sql =
        "SELECT study_id, patient_id, sample_id, chromosome, start, end, segment_mean, number_of_probes FROM copy_number_segment LIMIT 1000";
    try {
      List data =
          jdbcClient
              .sql(sql)
              .query(
                  (rs, rowNum) -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("studyId", rs.getString("study_id"));
                    map.put("patientId", rs.getString("patient_id"));
                    map.put("sampleId", rs.getString("sample_id"));
                    map.put("chromosome", rs.getString("chromosome"));
                    map.put("start", rs.getLong("start"));
                    map.put("end", rs.getLong("end"));
                    map.put("segmentMean", rs.getDouble("segment_mean"));
                    map.put("numberOfProbes", rs.getInt("number_of_probes"));
                    return map;
                  })
              .list();
      return ResponseEntity.ok(data);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }

  @PostMapping(
      value = "/studies/tags/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<CancerStudyTagsDTO>> fetchStudyTags(
      @RequestBody(required = false) List<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return ResponseEntity.ok(Collections.emptyList());
    }
    try {
      String sql =
          """
          SELECT
              cs.cancer_study_id,
              cs.cancer_study_identifier,
              cst.tags
          FROM cancer_study_tags cst
          INNER JOIN cancer_study cs ON cst.cancer_study_id = cs.cancer_study_id
          WHERE cs.cancer_study_identifier IN (:studyIds)
          """;
      List<CancerStudyTagsDTO> tags =
          jdbcClient
              .sql(sql)
              .param("studyIds", studyIds)
              .query(
                  (rs, rowNum) -> {
                    String rawJson = rs.getString("tags");
                    return new CancerStudyTagsDTO(
                        rs.getInt("cancer_study_id"),
                        rs.getString("cancer_study_identifier"),
                        (rawJson == null || rawJson.isBlank()) ? "{}" : rawJson);
                  })
              .list();
      return ResponseEntity.ok(tags);
    } catch (Exception e) {
      return ResponseEntity.ok(Collections.emptyList());
    }
  }
}
