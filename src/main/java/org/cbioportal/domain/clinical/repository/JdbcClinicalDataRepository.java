package org.cbioportal.domain.clinical.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalData;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.common.StringDeduplicator;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.cbioportal.domain.studyview.StudyViewFilterSqlBuilder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcClinicalDataRepository implements ClinicalDataRepository {

  private static final RowMapper<ClinicalData> STREAMING_ID_ROW_MAPPER =
      (rs, rowNum) ->
          ClinicalData.idOnly(
              rs.getInt(1), // 1: internal_id
              rs.getString(2), // 2: sampleId
              rs.getString(3), // 3: patientId
              rs.getString(4), // 4: studyId
              rs.getString(5) // 5: attrId
              );

  private static final RowMapper<ClinicalData> STREAMING_SUMMARY_ROW_MAPPER =
      (rs, rowNum) ->
          ClinicalData.summary(
              rs.getInt(1), // 1: internal_id
              rs.getString(2), // 2: sampleId
              rs.getString(3), // 3: patientId
              rs.getString(4), // 4: studyId
              rs.getString(5), // 5: attrId
              rs.getString(6) // 6: attrValue
              );

  private static final RowMapper<ClinicalData> STREAMING_DETAILED_ROW_MAPPER =
      (rs, rowNum) -> {
        int cancerStudyId = rs.getInt(12); // 12: cancerStudyId
        String studyId = rs.getString(4); // 4: studyId
        String attrId = rs.getString(5); // 5: attrId
        ClinicalAttribute attr =
            new ClinicalAttribute(
                attrId,
                rs.getString(7), // 7: displayName
                rs.getString(8), // 8: description
                rs.getString(9), // 9: datatype
                rs.getBoolean(10), // 10: patientAttribute
                rs.getString(11), // 11: priority
                cancerStudyId,
                studyId);
        return new ClinicalData(
            rs.getInt(1), // 1: internal_id
            rs.getString(2), // 2: sampleId
            rs.getString(3), // 3: patientId
            studyId,
            attrId,
            rs.getString(6), // 6: attrValue
            attr);
      };

  private static final RowMapper<ClinicalDataCount> CLINICAL_DATA_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalDataCount(
              rs.getString(1), // 1: attributeId
              rs.getString(2), // 2: value
              rs.getInt(3) // 3: count
              );

  private final JdbcClient jdbcClient;

  public JdbcClinicalDataRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<ClinicalData> getPatientClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildStudyViewClinicalDataSql(
            studyViewFilterContext, filteredAttributes, ClinicalDataType.PATIENT, params);
    StringDeduplicator deduplicator = new StringDeduplicator(128);
    return jdbcClient
        .sql(sql)
        .params(params)
        .query(deduplicatedSummaryMapper(deduplicator))
        .list();
  }

  @Override
  public Stream<ClinicalData> streamPatientClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildStudyViewClinicalDataSql(
            studyViewFilterContext, filteredAttributes, ClinicalDataType.PATIENT, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_SUMMARY_ROW_MAPPER).stream();
  }

  @Override
  public List<ClinicalData> getSampleClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildStudyViewClinicalDataSql(
            studyViewFilterContext, filteredAttributes, ClinicalDataType.SAMPLE, params);
    StringDeduplicator deduplicator = new StringDeduplicator(128);
    return jdbcClient
        .sql(sql)
        .params(params)
        .query(deduplicatedSummaryMapper(deduplicator))
        .list();
  }

  @Override
  public Stream<ClinicalData> streamSampleClinicalData(
      StudyViewFilterContext studyViewFilterContext, List<String> filteredAttributes) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildStudyViewClinicalDataSql(
            studyViewFilterContext, filteredAttributes, ClinicalDataType.SAMPLE, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_SUMMARY_ROW_MAPPER).stream();
  }

  @Override
  public List<ClinicalDataCountItem> getClinicalDataCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds) {
    Map<String, Object> params = new LinkedHashMap<>();
    List<String> unionBranches = new ArrayList<>(3);

    String sampleCohortSubquery =
        StudyViewFilterSqlBuilder.buildSampleUniqueIdsSubquery(studyViewFilterContext, params);
    List<String> studyIds = studyViewFilterContext.effectiveStudyIds();
    if (!studyIds.isEmpty()) {
      params.put("cdc_studyIds", studyIds);
    }

    if (sampleAttributeIds != null && !sampleAttributeIds.isEmpty()) {
      params.put("cdc_sampleAttrIds", sampleAttributeIds);
      unionBranches.add(
          buildCountBranchByStudyViewFilter(
              "sample", "cdc_sampleAttrIds", false, sampleCohortSubquery, !studyIds.isEmpty()));
    }
    if (patientAttributeIds != null && !patientAttributeIds.isEmpty()) {
      params.put("cdc_patientAttrIds", patientAttributeIds);
      unionBranches.add(
          buildCountBranchByStudyViewFilter(
              "patient", "cdc_patientAttrIds", false, sampleCohortSubquery, !studyIds.isEmpty()));
    }
    if (conflictingAttributeIds != null && !conflictingAttributeIds.isEmpty()) {
      params.put("cdc_conflictingAttrIds", conflictingAttributeIds);
      unionBranches.add(
          buildCountBranchByStudyViewFilter(
              "patient",
              "cdc_conflictingAttrIds",
              true,
              sampleCohortSubquery,
              !studyIds.isEmpty()));
    }

    if (unionBranches.isEmpty()) {
      return List.of();
    }

    String sql = String.join(" UNION ALL ", unionBranches) + " SETTINGS use_query_cache = 1";
    List<ClinicalDataCount> flatCounts =
        jdbcClient.sql(sql).params(params).query(CLINICAL_DATA_COUNT_ROW_MAPPER).list();
    return groupCountsByAttribute(flatCounts);
  }

  @Override
  public List<ClinicalDataCountItem> getClinicalDataCountsForEnrichments(
      List<String> sampleUniqueIds,
      List<String> patientUniqueIds,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds) {
    Map<String, Object> params = new LinkedHashMap<>();
    List<String> unionBranches = new ArrayList<>(3);

    if (sampleAttributeIds != null
        && !sampleAttributeIds.isEmpty()
        && sampleUniqueIds != null
        && !sampleUniqueIds.isEmpty()) {
      params.put("enr_sampleAttrIds", sampleAttributeIds);
      params.put("enr_sampleUniqueIds", sampleUniqueIds);
      unionBranches.add(
          buildEnrichmentCountBranch(
              "sample", "enr_sampleAttrIds", "enr_sampleUniqueIds", false));
    }
    if (patientAttributeIds != null
        && !patientAttributeIds.isEmpty()
        && patientUniqueIds != null
        && !patientUniqueIds.isEmpty()) {
      params.put("enr_patientAttrIds", patientAttributeIds);
      params.put("enr_patientUniqueIds", patientUniqueIds);
      unionBranches.add(
          buildEnrichmentCountBranch(
              "patient", "enr_patientAttrIds", "enr_patientUniqueIds", false));
    }
    if (conflictingAttributeIds != null
        && !conflictingAttributeIds.isEmpty()
        && sampleUniqueIds != null
        && !sampleUniqueIds.isEmpty()) {
      params.put("enr_conflictingAttrIds", conflictingAttributeIds);
      params.putIfAbsent("enr_sampleUniqueIds", sampleUniqueIds);
      unionBranches.add(
          buildEnrichmentCountBranch(
              "patient", "enr_conflictingAttrIds", "enr_sampleUniqueIds", true));
    }

    if (unionBranches.isEmpty()) {
      return List.of();
    }

    String sql = String.join(" UNION ALL ", unionBranches);
    List<ClinicalDataCount> flatCounts =
        jdbcClient.sql(sql).params(params).query(CLINICAL_DATA_COUNT_ROW_MAPPER).list();
    return groupCountsByAttribute(flatCounts);
  }

  @Override
  public List<ClinicalData> fetchClinicalDataId(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildFetchSelectPrefix("ID", clinicalDataType)
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_ID_ROW_MAPPER).list();
  }

  @Override
  public List<ClinicalData> fetchClinicalDataSummary(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildFetchSelectPrefix("SUMMARY", clinicalDataType)
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params);
    StringDeduplicator deduplicator = new StringDeduplicator(128);
    return jdbcClient
        .sql(sql)
        .params(params)
        .query(deduplicatedSummaryMapper(deduplicator))
        .list();
  }

  @Override
  public Stream<ClinicalData> streamClinicalDataSummary(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildFetchSelectPrefix("SUMMARY", clinicalDataType)
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_SUMMARY_ROW_MAPPER).stream();
  }

  @Override
  public List<ClinicalData> fetchClinicalDataSummaryForEnrichments(
      List<String> sampleUniqueIds,
      List<String> patientUniqueIds,
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds) {
    Map<String, Object> params = new LinkedHashMap<>();
    List<String> unionBranches = new ArrayList<>(3);

    if (sampleAttributeIds != null
        && !sampleAttributeIds.isEmpty()
        && sampleUniqueIds != null
        && !sampleUniqueIds.isEmpty()) {
      params.put("enr_sampleAttrIds", sampleAttributeIds);
      params.put("enr_sampleUniqueIds", sampleUniqueIds);
      unionBranches.add(
          buildEnrichmentSummaryBranch(
              "sample", "enr_sampleAttrIds", "enr_sampleUniqueIds", false));
    }
    if (patientAttributeIds != null
        && !patientAttributeIds.isEmpty()
        && patientUniqueIds != null
        && !patientUniqueIds.isEmpty()) {
      params.put("enr_patientAttrIds", patientAttributeIds);
      params.put("enr_patientUniqueIds", patientUniqueIds);
      unionBranches.add(
          buildEnrichmentSummaryBranch(
              "patient", "enr_patientAttrIds", "enr_patientUniqueIds", false));
    }
    if (conflictingAttributeIds != null
        && !conflictingAttributeIds.isEmpty()
        && sampleUniqueIds != null
        && !sampleUniqueIds.isEmpty()) {
      params.put("enr_conflictingAttrIds", conflictingAttributeIds);
      params.putIfAbsent("enr_sampleUniqueIds", sampleUniqueIds);
      unionBranches.add(
          buildEnrichmentSummaryBranch(
              "patient", "enr_conflictingAttrIds", "enr_sampleUniqueIds", true));
    }

    if (unionBranches.isEmpty()) {
      return List.of();
    }

    String sql = String.join(" UNION ALL ", unionBranches);
    StringDeduplicator deduplicator = new StringDeduplicator(256);
    return jdbcClient
        .sql(sql)
        .params(params)
        .query(deduplicatedSummaryMapper(deduplicator))
        .list();
  }

  @Override
  public List<ClinicalData> fetchClinicalDataDetailed(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildFetchSelectPrefix("DETAILED", clinicalDataType)
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_DETAILED_ROW_MAPPER).list();
  }

  @Override
  public Stream<ClinicalData> streamClinicalDataDetailed(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildFetchSelectPrefix("DETAILED", clinicalDataType)
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params);
    return jdbcClient.sql(sql).params(params).query(STREAMING_DETAILED_ROW_MAPPER).stream();
  }

  @Override
  public int fetchClinicalDataMeta(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType) {
    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        "SELECT COUNT(*) FROM clinical_data_derived AS cd"
            + buildFetchWhereClause(uniqueIds, attributeIds, studyIds, clinicalDataType, params)
            + " SETTINGS use_query_cache = 1";
    return jdbcClient.sql(sql).params(params).query((rs, rowNum) -> rs.getInt(1)).single();
  }

  private static RowMapper<ClinicalData> deduplicatedSummaryMapper(
      StringDeduplicator deduplicator) {
    return (rs, rowNum) ->
        ClinicalData.summary(
            rs.getInt(1), // 1: internal_id
            rs.getString(2), // 2: sampleId
            rs.getString(3), // 3: patientId
            deduplicator.intern(rs.getString(4)), // 4: studyId
            deduplicator.intern(rs.getString(5)), // 5: attrId
            rs.getString(6) // 6: attrValue
            );
  }

  private static String buildStudyViewClinicalDataSql(
      StudyViewFilterContext ctx,
      List<String> filteredAttributes,
      ClinicalDataType dataType,
      Map<String, Object> params) {
    boolean sampleLevel = dataType == ClinicalDataType.SAMPLE;
    String sampleIdExpr =
        sampleLevel
            ? "replaceOne(sample_unique_id, concat(cancer_study_identifier, '_'), '')"
            : "CAST(NULL AS Nullable(String))";
    String filterClause =
        sampleLevel
            ? StudyViewFilterSqlBuilder.applyUsingSampleId("sample_unique_id", ctx, params)
            : StudyViewFilterSqlBuilder.applyUsingPatientId("patient_unique_id", ctx, params);

    StringBuilder sql =
        new StringBuilder("SELECT internal_id, ")
            .append(sampleIdExpr)
            .append(", replaceOne(patient_unique_id, concat(cancer_study_identifier, '_'), ''), ")
            .append("cancer_study_identifier, attribute_name, attribute_value ")
            .append("FROM clinical_data_derived WHERE ")
            .append(filterClause);

    List<String> studyIds = ctx.effectiveStudyIds();
    if (!studyIds.isEmpty()) {
      params.put("cd_studyIds", studyIds);
      sql.append(" AND cancer_study_identifier IN (:cd_studyIds)");
    }
    if (filteredAttributes != null && !filteredAttributes.isEmpty()) {
      params.put("cd_attributeIds", filteredAttributes);
      sql.append(" AND attribute_name IN (:cd_attributeIds)");
    }
    sql.append(" AND type = '").append(dataType.dbValue()).append("'");
    return sql.toString();
  }

  private static String buildFetchSelectPrefix(
      String mode, ClinicalDataType clinicalDataType) {
    String sampleExpr =
        clinicalDataType == ClinicalDataType.SAMPLE
            ? "replaceOne(cd.sample_unique_id, concat(cd.cancer_study_identifier, '_'), '')"
            : "CAST(NULL AS Nullable(String))";
    return switch (mode) {
      case "ID" ->
          "SELECT cd.internal_id, "
              + sampleExpr
              + ", replaceOne(cd.patient_unique_id, concat(cd.cancer_study_identifier, '_'), ''), "
              + "cd.cancer_study_identifier, cd.attribute_name "
              + "FROM clinical_data_derived AS cd";
      case "DETAILED" ->
          "SELECT cd.internal_id, "
              + sampleExpr
              + ", replaceOne(cd.patient_unique_id, concat(cd.cancer_study_identifier, '_'), ''), "
              + "cd.cancer_study_identifier, cd.attribute_name, cd.attribute_value, "
              + "if(cam.cancer_study_id = 0, NULL, cam.display_name), "
              + "if(cam.cancer_study_id = 0, NULL, cam.description), "
              + "if(cam.cancer_study_id = 0, NULL, cam.datatype), "
              + "if(cam.cancer_study_id = 0, 0, cam.patient_attribute), "
              + "if(cam.cancer_study_id = 0, NULL, cam.priority), "
              + "if(cam.cancer_study_id = 0, 0, cam.cancer_study_id) "
              + "FROM clinical_data_derived AS cd "
              + "LEFT JOIN cancer_study AS cs ON cd.cancer_study_identifier = cs.cancer_study_identifier "
              + "LEFT JOIN clinical_attribute_meta AS cam "
              + "ON cd.attribute_name = cam.attr_id AND cs.cancer_study_id = cam.cancer_study_id";
      default ->
          "SELECT cd.internal_id, "
              + sampleExpr
              + ", replaceOne(cd.patient_unique_id, concat(cd.cancer_study_identifier, '_'), ''), "
              + "cd.cancer_study_identifier, cd.attribute_name, cd.attribute_value "
              + "FROM clinical_data_derived AS cd";
    };
  }

  private static String buildFetchWhereClause(
      List<String> uniqueIds,
      List<String> attributeIds,
      List<String> studyIds,
      ClinicalDataType clinicalDataType,
      Map<String, Object> params) {
    StringBuilder where = new StringBuilder(" WHERE cd.type = :clinicalDataType");
    params.put("clinicalDataType", clinicalDataType.dbValue());

    if (studyIds != null && !studyIds.isEmpty()) {
      params.put("studyIds", studyIds);
      where.append(" AND cd.cancer_study_identifier IN (:studyIds)");
    }
    if (uniqueIds != null && !uniqueIds.isEmpty()) {
      params.put("uniqueIds", uniqueIds);
      if (clinicalDataType == ClinicalDataType.SAMPLE) {
        where.append(" AND cd.sample_unique_id IN (:uniqueIds)");
      } else {
        where.append(" AND cd.patient_unique_id IN (:uniqueIds)");
      }
    }
    if (attributeIds != null && !attributeIds.isEmpty()) {
      params.put("attributeIds", attributeIds);
      where.append(" AND cd.attribute_name IN (:attributeIds)");
    }
    return where.toString();
  }

  private static String buildCountBranchByStudyViewFilter(
      String type,
      String attrParamName,
      boolean isConflicting,
      String sampleCohortSubquery,
      boolean hasStudyIds) {
    String joinClause =
        isConflicting
            ? " LEFT JOIN sample_derived AS sd ON cdd.patient_unique_id = sd.patient_unique_id"
            : "";
    String studyClause =
        hasStudyIds ? "cdd.cancer_study_identifier IN (:cdc_studyIds) AND " : "";
    String cohortClause =
        "sample".equals(type)
            ? "cdd.sample_unique_id IN (" + sampleCohortSubquery + ")"
            : "cdd.patient_unique_id IN (SELECT patient_unique_id FROM sample_derived WHERE sample_unique_id IN ("
                + sampleCohortSubquery
                + "))";
    String totalCohortCountExpr =
        ("sample".equals(type) || isConflicting)
            ? "SELECT count(DISTINCT sample_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
                + sampleCohortSubquery
                + ")"
            : "SELECT count(DISTINCT patient_unique_id) FROM sample_derived WHERE sample_unique_id IN ("
                + sampleCohortSubquery
                + ")";

    return "(WITH clinical_data_query AS ("
        + "SELECT attribute_name AS attributeId, attribute_value AS value, cast(count(*) AS Int32) AS count "
        + "FROM clinical_data_derived AS cdd"
        + joinClause
        + " WHERE "
        + studyClause
        + StudyViewFilterSqlBuilder.normalizeAttributeValueSql("attribute_value")
        + " != 'NA' AND "
        + cohortClause
        + " AND attribute_name IN (:"
        + attrParamName
        + ") GROUP BY attribute_name, value"
        + "), clinical_data_sum AS ("
        + "SELECT attributeId, sum(count) AS sum FROM clinical_data_query GROUP BY attributeId"
        + ") SELECT attributeId, value, count FROM clinical_data_query "
        + "UNION ALL SELECT attributeId, 'NA' AS value, cast((("
        + totalCohortCountExpr
        + ") - clinical_data_sum.sum) AS Int32) AS count "
        + "FROM clinical_data_sum WHERE count > 0)";
  }

  private static String buildEnrichmentCountBranch(
      String type, String attrParam, String uniqueIdsParam, boolean isConflicting) {
    String joinClause =
        isConflicting
            ? " LEFT JOIN sample_derived AS sd ON cdd.patient_unique_id = sd.patient_unique_id"
            : "";
    String idCol =
        isConflicting
            ? "sd.sample_unique_id"
            : ("sample".equals(type) ? "cdd.sample_unique_id" : "cdd.patient_unique_id");
    return "SELECT attribute_name, attribute_value, cast(count(*) AS Int32) "
        + "FROM clinical_data_derived AS cdd"
        + joinClause
        + " WHERE NOT ("
        + StudyViewFilterSqlBuilder.isAttributeValueNaSql("attribute_value")
        + ") AND "
        + idCol
        + " IN (:"
        + uniqueIdsParam
        + ") AND attribute_name IN (:"
        + attrParam
        + ") GROUP BY attribute_name, attribute_value";
  }

  private static String buildEnrichmentSummaryBranch(
      String type, String attrParam, String uniqueIdsParam, boolean isConflicting) {
    String sampleIdExpr =
        isConflicting
            ? "replaceOne(sd.sample_unique_id, concat(cd.cancer_study_identifier, '_'), '')"
            : ("sample".equals(type)
                ? "replaceOne(cd.sample_unique_id, concat(cd.cancer_study_identifier, '_'), '')"
                : "CAST(NULL AS Nullable(String))");
    String joinClause =
        isConflicting
            ? " INNER JOIN sample_derived AS sd ON cd.patient_unique_id = sd.patient_unique_id"
            : "";
    String idCol =
        isConflicting
            ? "sd.sample_unique_id"
            : ("sample".equals(type) ? "cd.sample_unique_id" : "cd.patient_unique_id");

    return "SELECT cd.internal_id, "
        + sampleIdExpr
        + ", replaceOne(cd.patient_unique_id, concat(cd.cancer_study_identifier, '_'), ''), "
        + "cd.cancer_study_identifier, cd.attribute_name, cd.attribute_value "
        + "FROM clinical_data_derived AS cd"
        + joinClause
        + " WHERE cd.type = '"
        + type
        + "' AND "
        + idCol
        + " IN (:"
        + uniqueIdsParam
        + ") AND cd.attribute_name IN (:"
        + attrParam
        + ")";
  }

  private static List<ClinicalDataCountItem> groupCountsByAttribute(
      List<ClinicalDataCount> flatCounts) {
    if (flatCounts.isEmpty()) {
      return List.of();
    }
    Map<String, List<ClinicalDataCount>> byAttr = new LinkedHashMap<>();
    for (ClinicalDataCount count : flatCounts) {
      byAttr.computeIfAbsent(count.attributeId(), k -> new ArrayList<>()).add(count);
    }
    List<ClinicalDataCountItem> items = new ArrayList<>(byAttr.size());
    for (Map.Entry<String, List<ClinicalDataCount>> entry : byAttr.entrySet()) {
      items.add(new ClinicalDataCountItem(entry.getKey(), List.copyOf(entry.getValue())));
    }
    return List.copyOf(items);
  }
}