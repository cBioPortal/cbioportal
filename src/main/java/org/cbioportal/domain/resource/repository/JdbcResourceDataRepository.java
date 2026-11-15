package org.cbioportal.domain.resource.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.cbioportal.domain.resource.ResourceColumnFilter;
import org.cbioportal.domain.resource.ResourceColumnInfo;
import org.cbioportal.domain.resource.ResourceContractRow;
import org.cbioportal.domain.resource.ResourceFacetOption;
import org.cbioportal.domain.resource.ResourceMetadataFacetValue;
import org.cbioportal.domain.resource.ResourceMetadataField;
import org.cbioportal.domain.resource.ResourceMetadataKeyStats;
import org.cbioportal.domain.resource.ResourceMetadataRange;
import org.cbioportal.domain.resource.ResourceMetadataSchema;
import org.cbioportal.domain.resource.ResourceNumericRange;
import org.cbioportal.domain.resource.ResourceTableCounts;
import org.cbioportal.domain.resource.ResourceTableMetadataView;
import org.cbioportal.domain.resource.ResourceTableQuery;
import org.cbioportal.domain.resource.ResourceTableRow;
import org.cbioportal.domain.resource.ResourceTableTab;
import org.cbioportal.domain.resource.ResourceTabsRequest;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcResourceDataRepository implements ResourceDataRepository {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private static final int KEY_DISCOVERY_SAMPLE_ROWS = 10_000;
  private static final long KEY_DISCOVERY_MAX_MEMORY_BYTES = 268_435_456L; // 256 MiB
  private static final int FACET_OPTION_CAP_PER_KEY = 200;

  private static Map<String, Object> parseJsonMap(String rawJson) {
    if (rawJson == null || rawJson.isBlank()) {
      return Map.of();
    }
    try {
      JsonNode root = OBJECT_MAPPER.readTree(rawJson);
      if (root == null || !root.isObject()) {
        return Map.of();
      }
      Map<String, Object> result = new LinkedHashMap<>();
      var fields = root.fields();
      while (fields.hasNext()) {
        var entry = fields.next();
        result.put(entry.getKey(), toJavaValue(entry.getValue()));
      }
      return Collections.unmodifiableMap(result);
    } catch (Exception e) {
      return Map.of();
    }
  }

  private static Object toJavaValue(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (node.isBoolean()) {
      return node.booleanValue();
    }
    if (node.isIntegralNumber()) {
      return node.canConvertToInt() ? node.intValue() : node.longValue();
    }
    if (node.isFloatingPointNumber()) {
      return node.doubleValue();
    }
    if (node.isTextual()) {
      return node.textValue();
    }
    return node.toString();
  }

  private static final RowMapper<ResourceTableTab> TAB_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceTableTab(
              rs.getString(1), // 1: resourceId
              rs.getString(2), // 2: label
              rs.getLong(3), // 3: totalCount
              rs.getLong(4), // 4: patientCount
              rs.getLong(5) // 5: sampleCount
              );

  private static final RowMapper<ResourceTableRow> TABLE_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceTableRow(
              rs.getString(1), // 1: studyId
              rs.getString(2), // 2: resourceId
              rs.getString(3), // 3: resourceDisplayName
              rs.getString(4), // 4: resourceType
              rs.getString(5), // 5: patientId
              rs.getString(6), // 6: sampleId
              rs.getString(7), // 7: url
              rs.getString(8), // 8: displayName
              parseJsonMap(rs.getString(9)) // 9: metadata
              );

  private static final RowMapper<ResourceTableCounts> COUNTS_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceTableCounts(
              rs.getLong(1), // 1: rowCount
              rs.getLong(2), // 2: patientCount
              rs.getLong(3), // 3: sampleCount
              rs.getLong(4), // 4: distinctResourceDisplayNames
              rs.getLong(5), // 5: distinctScopes
              rs.getLong(6) // 6: distinctDisplayNames
              );

  private static final RowMapper<ResourceContractRow> CONTRACT_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceContractRow(
              rs.getString(1), // 1: customMetadata
              rs.getString(2) // 2: firstStudy
              );

  private static final RowMapper<ResourceMetadataKeyStats> KEY_STATS_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceMetadataKeyStats(
              rs.getString(1), // 1: metaKey
              rs.getLong(2), // 2: nonBlankCount
              rs.getLong(3) // 3: numericCount
              );

  private static final RowMapper<ResourceMetadataFacetValue> FACET_VALUE_ROW_MAPPER =
      (rs, rowNum) ->
          new ResourceMetadataFacetValue(
              rs.getString(1), // 1: metaKey
              rs.getString(2), // 2: value
              rs.getLong(3) // 3: count
              );

  private static final RowMapper<ResourceMetadataRange> RANGE_ROW_MAPPER =
      (rs, rowNum) -> {
        double minVal = rs.getDouble(2); // 2: minValue
        Double minObj = rs.wasNull() ? null : minVal;
        double maxVal = rs.getDouble(3); // 3: maxValue
        Double maxObj = rs.wasNull() ? null : maxVal;
        return new ResourceMetadataRange(
            rs.getString(1), // 1: metaKey
            minObj,
            maxObj);
      };

  private static final String FROM_CLAUSE =
      """
      FROM resource AS rdata
      INNER JOIN cancer_study AS cs ON cs.cancer_study_id = rdata.cancer_study_id
      LEFT JOIN resource_definition AS rdef
          ON rdef.resource_id = rdata.resource_id
         AND rdef.cancer_study_id = rdata.cancer_study_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcResourceDataRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<ResourceTableTab> getResourceTableTabs(ResourceTabsRequest request) {
    if (request == null || request.studyIds() == null || request.studyIds().isEmpty()) {
      return List.of();
    }
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyIds", request.studyIds());

    StringBuilder sql =
        new StringBuilder(
                """
                SELECT
                    rdata.resource_id,
                    coalesce(
                        nullIf(argMinIf(rdef.display_name, cs.cancer_study_identifier, rdef.display_name != ''), ''),
                        rdata.resource_id
                    ) AS label,
                    count(*) AS totalCount,
                    count(DISTINCT if(rdata.patient_id IS NULL, NULL, concat(cs.cancer_study_identifier, '_', rdata.patient_id))) AS patientCount,
                    count(DISTINCT if(rdata.sample_id IS NULL, NULL, concat(cs.cancer_study_identifier, '_', rdata.sample_id))) AS sampleCount
                """)
            .append(FROM_CLAUSE)
            .append(" WHERE cs.cancer_study_identifier IN (:studyIds)");

    appendCohortScope(
        sql,
        params,
        request.hasPatients(),
        request.hasSamples(),
        request.multiStudy(),
        List.of(request.patientIdsArray()),
        List.of(request.sampleIdsArray()),
        List.of(request.patientTuplesArray()),
        List.of(request.sampleTuplesArray()));

    sql.append(
        " GROUP BY rdata.resource_id ORDER BY rdata.resource_id ASC SETTINGS use_query_cache = 1");
    return jdbcClient.sql(sql.toString()).params(params).query(TAB_ROW_MAPPER).list();
  }

  @Override
  public List<ResourceTableRow> getResourceTableRows(ResourceTableQuery query) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    String orderBy = buildOrderByClause(query, params);

    params.put("limit", query.limit());
    params.put("offset", query.offset());

    String sql =
        """
        SELECT
            cs.cancer_study_identifier,
            rdata.resource_id,
            coalesce(nullIf(rdef.display_name, ''), rdata.resource_id),
            rdata.resource_scope,
            rdata.patient_id,
            rdata.sample_id,
            rdata.url,
            rdata.display_name,
            rdata.metadata
        """
            + FROM_CLAUSE
            + baseWhere
            + orderBy
            + " LIMIT :limit OFFSET :offset";

    return jdbcClient.sql(sql).params(params).query(TABLE_ROW_MAPPER).list();
  }

  @Override
  public ResourceTableCounts getResourceTableCounts(ResourceTableQuery query) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    String sql =
        """
        SELECT
            count(*),
            countDistinctIf(concat(cs.cancer_study_identifier, '_', rdata.patient_id), rdata.patient_id IS NOT NULL AND rdata.resource_scope IN ('PATIENT', 'SAMPLE')),
            countDistinctIf(concat(cs.cancer_study_identifier, '_', rdata.sample_id), rdata.sample_id IS NOT NULL AND rdata.resource_scope = 'SAMPLE'),
            uniqExact(coalesce(nullIf(rdef.display_name, ''), rdata.resource_id)),
            uniqExact(rdata.resource_scope),
            uniqExact(ifNull(rdata.display_name, ''))
        """
            + FROM_CLAUSE
            + baseWhere
            + " SETTINGS use_query_cache = 1";

    return jdbcClient
        .sql(sql)
        .params(params)
        .query(COUNTS_ROW_MAPPER)
        .optional()
        .orElseGet(ResourceTableCounts::empty);
  }

  @Override
  public ResourceTableMetadataView getResourceTableMetadata(ResourceTableQuery query) {
    List<ResourceContractRow> contracts = getResourceContracts(query);
    List<ResourceMetadataKeyStats> keyStats = getMetadataKeyStats(query);

    boolean allStudiesDeclared =
        !contracts.isEmpty() && contracts.stream().allMatch(ResourceContractRow::declared);
    List<ResourceMetadataSchema> parsedSchemas =
        contracts.stream()
            .filter(ResourceContractRow::declared)
            .map(row -> ResourceMetadataSchema.parse(row.customMetadata()))
            .toList();
    ResourceMetadataSchema mergedSchema = ResourceMetadataSchema.merge(parsedSchemas);
    Map<String, ResourceMetadataField> fieldsByKey = mergedSchema.fieldsByKey();
    Map<String, ResourceMetadataKeyStats> statsByKey = new LinkedHashMap<>();
    for (ResourceMetadataKeyStats stat : keyStats) {
      statsByKey.put(stat.key(), stat);
    }

    Set<String> orderedKeys = new LinkedHashSet<>(fieldsByKey.keySet());
    if (!allStudiesDeclared) {
      orderedKeys.addAll(statsByKey.keySet());
    }
    if (orderedKeys.isEmpty()) {
      return ResourceTableMetadataView.empty();
    }

    List<ResourceColumnInfo> columns = new ArrayList<>(orderedKeys.size());
    List<String> categoricalKeys = new ArrayList<>();
    List<String> numericKeys = new ArrayList<>();

    for (String key : orderedKeys) {
      ResourceMetadataField declared = fieldsByKey.get(key);
      ResourceMetadataKeyStats stat = statsByKey.get(key);
      boolean isNumeric =
          declared != null && declared.type() != null
              ? "number".equalsIgnoreCase(declared.type())
              : (stat != null && stat.isAutoDetectedNumeric());
      String dataType = isNumeric ? "number" : "string";
      String label =
          declared != null && declared.label() != null && !declared.label().isBlank()
              ? declared.label()
              : key;
      boolean filterable =
          declared != null && declared.filterable() != null ? declared.filterable() : true;
      boolean visible =
          declared != null && declared.visibleByDefault() != null
              ? declared.visibleByDefault()
              : true;
      String description = declared != null ? declared.description() : null;

      columns.add(
          new ResourceColumnInfo(
              ResourceColumnInfo.METADATA_COLUMN_PREFIX + key,
              label,
              ResourceColumnInfo.SOURCE_METADATA,
              dataType,
              filterable,
              true,
              visible,
              description));

      if (filterable) {
        if (isNumeric) {
          numericKeys.add(key);
        } else {
          categoricalKeys.add(key);
        }
      }
    }

    Map<String, List<ResourceFacetOption>> facets =
        categoricalKeys.isEmpty() ? Map.of() : queryCategoricalFacets(query, categoricalKeys);
    Map<String, ResourceNumericRange> ranges =
        numericKeys.isEmpty() ? Map.of() : queryNumericRanges(query, numericKeys);

    return new ResourceTableMetadataView(List.copyOf(columns), facets, ranges);
  }

  private List<ResourceContractRow> getResourceContracts(ResourceTableQuery query) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    String sql =
        "SELECT customMetadata, firstStudy FROM ("
            + "SELECT ifNull(rdef.custom_metadata, '') AS customMetadata, "
            + "min(cs.cancer_study_identifier) AS firstStudy "
            + FROM_CLAUSE
            + baseWhere
            + " GROUP BY customMetadata"
            + ") AS contracts ORDER BY firstStudy ASC";
    return jdbcClient.sql(sql).params(params).query(CONTRACT_ROW_MAPPER).list();
  }

  private List<ResourceMetadataKeyStats> getMetadataKeyStats(ResourceTableQuery query) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    params.put("sampleRows", KEY_DISCOVERY_SAMPLE_ROWS);
    params.put("maxMemoryBytes", KEY_DISCOVERY_MAX_MEMORY_BYTES);

    String sql =
        "SELECT metaKey, countIf(rawValue != '') AS nonBlankCount, "
            + "countIf(rawValue != '' AND parsedValue IS NOT NULL) AS numericCount "
            + "FROM (SELECT kv.1 AS metaKey, JSONExtractString(kv.2) AS rawValue, "
            + "toFloat64OrNull(rawValue) AS parsedValue FROM ("
            + "SELECT arrayJoin(JSONExtractKeysAndValuesRaw(metadataJson)) AS kv FROM ("
            + "SELECT ifNull(rdata.metadata, '{}') AS metadataJson "
            + FROM_CLAUSE
            + baseWhere
            + " AND rdata.metadata IS NOT NULL AND rdata.metadata != '' AND rdata.metadata != '{}' "
            + "LIMIT :sampleRows))) GROUP BY metaKey ORDER BY metaKey ASC "
            + "SETTINGS max_memory_usage = :maxMemoryBytes";
    return jdbcClient.sql(sql).params(params).query(KEY_STATS_ROW_MAPPER).list();
  }

  private Map<String, List<ResourceFacetOption>> queryCategoricalFacets(
      ResourceTableQuery query, List<String> categoricalKeys) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    params.put("metadataKeys", categoricalKeys);
    params.put("limitPerKey", FACET_OPTION_CAP_PER_KEY + 1);

    String sql =
        "SELECT metaKey, value, count(*) AS count FROM ("
            + "SELECT kv.1 AS metaKey, JSONExtractString(kv.2) AS value FROM ("
            + "SELECT arrayJoin(JSONExtractKeysAndValuesRaw(ifNull(rdata.metadata, '{}'))) AS kv "
            + FROM_CLAUSE
            + baseWhere
            + " AND rdata.metadata IS NOT NULL AND rdata.metadata != '' AND rdata.metadata != '{}'"
            + ")) WHERE value != '' AND metaKey IN (:metadataKeys) "
            + "GROUP BY metaKey, value ORDER BY metaKey ASC, value ASC "
            + "LIMIT :limitPerKey BY metaKey";

    List<ResourceMetadataFacetValue> rows =
        jdbcClient.sql(sql).params(params).query(FACET_VALUE_ROW_MAPPER).list();

    Map<String, List<ResourceFacetOption>> grouped = new LinkedHashMap<>();
    for (ResourceMetadataFacetValue r : rows) {
      grouped
          .computeIfAbsent(r.metaKey(), k -> new ArrayList<>())
          .add(new ResourceFacetOption(r.value(), r.count()));
    }

    Map<String, List<ResourceFacetOption>> result = new LinkedHashMap<>();
    for (Map.Entry<String, List<ResourceFacetOption>> entry : grouped.entrySet()) {
      if (entry.getValue().size() <= FACET_OPTION_CAP_PER_KEY) {
        result.put(
            ResourceColumnInfo.METADATA_COLUMN_PREFIX + entry.getKey(),
            List.copyOf(entry.getValue()));
      }
    }
    return Map.copyOf(result);
  }

  private Map<String, ResourceNumericRange> queryNumericRanges(
      ResourceTableQuery query, List<String> numericKeys) {
    Map<String, Object> params = new LinkedHashMap<>();
    String baseWhere = buildBaseWhereClause(query, params);
    params.put("metadataKeys", numericKeys);

    String sql =
        "SELECT metaKey, min(parsedValue) AS minValue, max(parsedValue) AS maxValue FROM ("
            + "SELECT kv.1 AS metaKey, toFloat64OrNull(JSONExtractString(kv.2)) AS parsedValue FROM ("
            + "SELECT arrayJoin(JSONExtractKeysAndValuesRaw(ifNull(rdata.metadata, '{}'))) AS kv "
            + FROM_CLAUSE
            + baseWhere
            + " AND rdata.metadata IS NOT NULL AND rdata.metadata != '' AND rdata.metadata != '{}'"
            + ") WHERE kv.1 IN (:metadataKeys)) WHERE parsedValue IS NOT NULL "
            + "GROUP BY metaKey ORDER BY metaKey ASC";

    List<ResourceMetadataRange> rows =
        jdbcClient.sql(sql).params(params).query(RANGE_ROW_MAPPER).list();
    Map<String, ResourceNumericRange> result = new LinkedHashMap<>();
    for (ResourceMetadataRange r : rows) {
      if (r.isUsable()) {
        result.put(
            ResourceColumnInfo.METADATA_COLUMN_PREFIX + r.metaKey(),
            new ResourceNumericRange(r.minValue(), r.maxValue()));
      }
    }
    return Map.copyOf(result);
  }

  private static String buildBaseWhereClause(
      ResourceTableQuery query, Map<String, Object> params) {
    params.put("resourceId", query.resourceId());
    params.put("studyIds", query.studyIds());

    StringBuilder sql =
        new StringBuilder(
            " WHERE rdata.resource_id = :resourceId AND cs.cancer_study_identifier IN (:studyIds)");

    appendCohortScope(
        sql,
        params,
        query.hasPatients(),
        query.hasSamples(),
        query.multiStudy(),
        List.of(query.patientIdsArray()),
        List.of(query.sampleIdsArray()),
        List.of(query.patientTuplesArray()),
        List.of(query.sampleTuplesArray()));

    if (query.search() != null && !query.search().isBlank()) {
      params.put("searchLike", "%" + query.search() + "%");
      params.put("searchRaw", query.search());
      sql.append(
          " AND (rdata.patient_id LIKE :searchLike OR rdata.sample_id LIKE :searchLike "
              + "OR rdata.url LIKE :searchLike "
              + "OR (rdata.metadata IS NOT NULL AND position(rdata.metadata, :searchRaw) > 0))");
    }

    if (query.filters() != null && !query.filters().isEmpty()) {
      for (int i = 0; i < query.filters().size(); i++) {
        ResourceColumnFilter filter = query.filters().get(i);
        if (filter == null || filter.columnId() == null || filter.operator() == null) {
          continue;
        }
        sql.append(" AND ").append(buildColumnFilterPredicate(filter, i, params));
      }
    }
    return sql.toString();
  }

  private static void appendCohortScope(
      StringBuilder sql,
      Map<String, Object> params,
      boolean hasPatients,
      boolean hasSamples,
      boolean multiStudy,
      List<String> patientIds,
      List<String> sampleIds,
      List<String> patientTuples,
      List<String> sampleTuples) {
    if (hasPatients && hasSamples) {
      params.put("sampleIds", sampleIds);
      params.put("patientIds", patientIds);
      sql.append(" AND ((rdata.sample_id IS NOT NULL AND rdata.sample_id IN (:sampleIds)");
      if (multiStudy) {
        params.put("sampleTuples", sampleTuples);
        sql.append(
            " AND concat(cs.cancer_study_identifier, '_', rdata.sample_id) IN (:sampleTuples)");
      }
      sql.append(") OR (rdata.sample_id IS NULL AND rdata.patient_id IN (:patientIds)");
      if (multiStudy) {
        params.put("patientTuples", patientTuples);
        sql.append(
            " AND concat(cs.cancer_study_identifier, '_', rdata.patient_id) IN (:patientTuples)");
      }
      sql.append("))");
    } else if (hasPatients) {
      params.put("patientIds", patientIds);
      sql.append(" AND rdata.patient_id IN (:patientIds)");
      if (multiStudy) {
        params.put("patientTuples", patientTuples);
        sql.append(
            " AND concat(cs.cancer_study_identifier, '_', rdata.patient_id) IN (:patientTuples)");
      }
    } else if (hasSamples) {
      params.put("sampleIds", sampleIds);
      sql.append(" AND rdata.sample_id IN (:sampleIds)");
      if (multiStudy) {
        params.put("sampleTuples", sampleTuples);
        sql.append(
            " AND concat(cs.cancer_study_identifier, '_', rdata.sample_id) IN (:sampleTuples)");
      }
    }
  }

  private static String buildColumnFilterPredicate(
      ResourceColumnFilter filter, int idx, Map<String, Object> params) {
    String targetExpr;
    if (filter.metadataColumn()) {
      String metaKeyParam = "rf_mkey_" + idx;
      params.put(metaKeyParam, filter.metadataKey());
      targetExpr = "JSONExtractString(ifNull(rdata.metadata, '{}'), :" + metaKeyParam + ")";
    } else {
      targetExpr =
          switch (filter.columnId()) {
            case "patientId" -> "rdata.patient_id";
            case "sampleId" -> "rdata.sample_id";
            case "url" -> "rdata.url";
            case "displayName" -> "rdata.display_name";
            default -> null;
          };
      if (targetExpr == null) {
        return "1 = 1";
      }
    }

    String op = filter.operator();
    List<String> vals = filter.values();
    boolean emptyVals = vals == null || vals.isEmpty();

    if (("in".equals(op) || "equalsAny".equals(op)) && emptyVals) {
      return "1 = 0";
    }
    if (emptyVals) {
      return "1 = 1";
    }

    String valParam = "rf_val_" + idx;
    return switch (op) {
      case "contains" -> {
        params.put(valParam, "%" + vals.getFirst() + "%");
        yield targetExpr + " LIKE :" + valParam;
      }
      case "in", "equalsAny" -> {
        params.put(valParam, vals);
        yield targetExpr + " IN (:" + valParam + ")";
      }
      case "ne", "notEquals" -> {
        params.put(valParam, vals.getFirst());
        yield targetExpr + " != :" + valParam;
      }
      case "notIn" -> {
        params.put(valParam, vals);
        yield targetExpr + " NOT IN (:" + valParam + ")";
      }
      case "between" -> {
        if (vals.size() == 2 && filter.metadataColumn()) {
          String lowParam = valParam + "_low";
          String highParam = valParam + "_high";
          params.put(lowParam, Double.parseDouble(vals.get(0)));
          params.put(highParam, Double.parseDouble(vals.get(1)));
          yield "toFloat64OrNull("
              + targetExpr
              + ") BETWEEN toFloat64(:"
              + lowParam
              + ") AND toFloat64(:"
              + highParam
              + ")";
        }
        yield "1 = 1";
      }
      default -> {
        params.put(valParam, vals.getFirst());
        yield targetExpr + " = :" + valParam;
      }
    };
  }

  private static String buildOrderByClause(
      ResourceTableQuery query, Map<String, Object> params) {
    String dir = "desc".equalsIgnoreCase(query.direction()) ? "DESC" : "ASC";
    String sortBy = query.sortBy();
    if (sortBy == null || sortBy.isBlank()) {
      return " ORDER BY rdata.patient_id ASC, rdata.sample_id ASC, rdata.internal_id ASC";
    }
    if (sortBy.startsWith(ResourceColumnInfo.METADATA_COLUMN_PREFIX)) {
      String metaKey = sortBy.substring(ResourceColumnInfo.METADATA_COLUMN_PREFIX.length());
      params.put("sortMetadataKey", metaKey);
      return " ORDER BY JSONExtractString(ifNull(rdata.metadata, '{}'), :sortMetadataKey) = '' ASC, "
          + "toFloat64OrNull(JSONExtractString(ifNull(rdata.metadata, '{}'), :sortMetadataKey)) "
          + dir
          + ", JSONExtractString(ifNull(rdata.metadata, '{}'), :sortMetadataKey) "
          + dir
          + ", rdata.internal_id ASC";
    }
    String col =
        switch (sortBy) {
          case "studyId" -> "cs.cancer_study_identifier";
          case "patientId" -> "rdata.patient_id";
          case "sampleId" -> "rdata.sample_id";
          case "url" -> "rdata.url";
          case "displayName" -> "rdata.display_name";
          case "resourceDisplayName" -> "rdef.display_name";
          default -> null;
        };
    if (col == null) {
      return " ORDER BY rdata.patient_id ASC, rdata.sample_id ASC, rdata.internal_id ASC";
    }
    return " ORDER BY " + col + " " + dir + ", rdata.internal_id ASC";
  }
}