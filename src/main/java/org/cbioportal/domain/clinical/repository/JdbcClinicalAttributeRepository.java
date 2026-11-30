package org.cbioportal.domain.clinical.repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalAttributeCount;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcClinicalAttributeRepository implements ClinicalAttributeRepository {

  private static final RowMapper<ClinicalAttribute> ID_ROW_MAPPER =
      (rs, rowNum) ->
          ClinicalAttribute.idOnly(
              rs.getString(1), // 1: cam.attr_id
              rs.getString(2), // 2: cam.datatype
              rs.getBoolean(3), // 3: cam.patient_attribute
              rs.getString(4) // 4: cs.cancer_study_identifier
              );

  private static final RowMapper<ClinicalAttribute> DETAILED_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalAttribute(
              rs.getString(1), // 1: cam.attr_id
              rs.getString(2), // 2: cam.display_name
              rs.getString(3), // 3: cam.description
              rs.getString(4), // 4: cam.datatype
              rs.getBoolean(5), // 5: cam.patient_attribute
              rs.getString(6), // 6: cam.priority
              rs.getInt(7), // 7: cam.cancer_study_id
              rs.getString(8) // 8: cs.cancer_study_identifier
              );

  private static final RowMapper<ClinicalAttributeCount> ATTR_COUNT_ROW_MAPPER =
      (rs, rowNum) ->
          new ClinicalAttributeCount(
              rs.getString(1), // 1: attr_id
              rs.getInt(2) // 2: count
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final Map<String, String> SORT_COLUMNS =
      Map.of(
          "attrId", "cam.attr_id",
          "displayName", "cam.display_name",
          "description", "cam.description",
          "datatype", "cam.datatype",
          "patientAttribute", "cam.patient_attribute",
          "priority", "cam.priority",
          "studyId", "cs.cancer_study_identifier");

  private final JdbcClient jdbcClient;

  public JdbcClinicalAttributeRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<ClinicalAttribute> getClinicalAttributesForStudies(Collection<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return List.of();
    }
    String sql =
        """
        SELECT
            cam.attr_id,
            cam.datatype,
            cam.patient_attribute,
            cs.cancer_study_identifier
        FROM clinical_attribute_meta AS cam
        INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cam.cancer_study_id
        WHERE cs.cancer_study_identifier IN (:studyIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyIds", studyIds).query(ID_ROW_MAPPER).list();
  }

  @Override
  public List<ClinicalAttribute> getClinicalAttributesForStudiesDetailed(
      Collection<String> studyIds) {
    if (studyIds == null || studyIds.isEmpty()) {
      return List.of();
    }
    String sql =
        """
        SELECT
            cam.attr_id,
            cam.display_name,
            cam.description,
            cam.datatype,
            cam.patient_attribute,
            cam.priority,
            cam.cancer_study_id,
            cs.cancer_study_identifier
        FROM clinical_attribute_meta AS cam
        INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cam.cancer_study_id
        WHERE cs.cancer_study_identifier IN (:studyIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyIds", studyIds).query(DETAILED_ROW_MAPPER).list();
  }

  @Override
  public Map<String, ClinicalDataType> getClinicalAttributeDatatypeMap() {
    String sql =
        """
        SELECT DISTINCT
            cam.attr_id,
            cam.patient_attribute
        FROM clinical_attribute_meta AS cam
        SETTINGS use_query_cache = 1
        """;
    Map<String, ClinicalDataType> map = new LinkedHashMap<>();
    jdbcClient
        .sql(sql)
        .query(
            (rs, rowNum) -> {
              map.put(
                  rs.getString(1), // 1: attr_id
                  ClinicalDataType.fromBooleanPatientLevel(rs.getBoolean(2)) // 2: patient_attribute
                  );
              return null;
            })
        .list();
    return Map.copyOf(map);
  }

  @Override
  public Optional<ClinicalAttribute> getClinicalAttributeInStudy(
      String studyId, String clinicalAttributeId, ProjectionType projection) {
    boolean idOnly = projection == ProjectionType.ID;
    String sql =
        (idOnly
                ? """
                  SELECT
                      cam.attr_id,
                      cam.datatype,
                      cam.patient_attribute,
                      cs.cancer_study_identifier
                  """
                : """
                  SELECT
                      cam.attr_id,
                      cam.display_name,
                      cam.description,
                      cam.datatype,
                      cam.patient_attribute,
                      cam.priority,
                      cam.cancer_study_id,
                      cs.cancer_study_identifier
                  """)
            + """
            FROM clinical_attribute_meta AS cam
            INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id
            WHERE cam.attr_id = :clinicalAttributeId
              AND cs.cancer_study_identifier = :studyId
            LIMIT 1
            SETTINGS use_query_cache = 1
            """;
    return jdbcClient
        .sql(sql)
        .param("clinicalAttributeId", clinicalAttributeId)
        .param("studyId", studyId)
        .query(idOnly ? ID_ROW_MAPPER : DETAILED_ROW_MAPPER)
        .optional();
  }

  @Override
  public List<ClinicalAttribute> getClinicalAttributes(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (studyIds != null && studyIds.isEmpty()) {
      return List.of();
    }
    boolean idOnly = projection == ProjectionType.ID;
    StringBuilder sql =
        new StringBuilder(
            idOnly
                ? """
                  SELECT
                      cam.attr_id,
                      cam.datatype,
                      cam.patient_attribute,
                      cs.cancer_study_identifier
                  FROM clinical_attribute_meta AS cam
                  INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id
                  """
                : """
                  SELECT
                      cam.attr_id,
                      cam.display_name,
                      cam.description,
                      cam.datatype,
                      cam.patient_attribute,
                      cam.priority,
                      cam.cancer_study_id,
                      cs.cancer_study_identifier
                  FROM clinical_attribute_meta AS cam
                  INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id
                  """);
    Map<String, Object> params = new LinkedHashMap<>();

    if (studyIds != null) {
      sql.append(" WHERE cs.cancer_study_identifier IN (:studyIds)");
      params.put("studyIds", studyIds);
    }

    if (sortBy != null && !sortBy.isBlank() && !idOnly) {
      String safeCol = SORT_COLUMNS.getOrDefault(sortBy, "cam.attr_id");
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY cam.attr_id ASC, cam.cancer_study_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(idOnly ? ID_ROW_MAPPER : DETAILED_ROW_MAPPER)
        .list();
  }

  @Override
  public CountMeta getMetaClinicalAttributes(Collection<String> studyIds) {
    if (studyIds != null && studyIds.isEmpty()) {
      return new CountMeta(0L);
    }
    if (studyIds == null) {
      String sql = "SELECT COUNT(*) FROM clinical_attribute_meta SETTINGS use_query_cache = 1";
      return jdbcClient.sql(sql).query(COUNT_META_ROW_MAPPER).single();
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM clinical_attribute_meta AS cam
        INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id
        WHERE cs.cancer_study_identifier IN (:studyIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyIds", studyIds).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public List<ClinicalAttributeCount> getClinicalAttributeCountsBySampleIds(
      Collection<SampleIdentifier> sampleIdentifiers) {
    if (sampleIdentifiers == null || sampleIdentifiers.isEmpty()) {
      return List.of();
    }
    List<String> compositeKeys =
        sampleIdentifiers.stream()
            .map(SampleIdentifier::toCompositeClickHouseKey)
            .distinct()
            .toList();
    String sql =
        """
        SELECT
            attribute_name,
            cast(count(*) AS Int32)
        FROM clinical_data_derived
        WHERE (
            (type = 'sample' AND sample_unique_id IN (:compositeKeys))
            OR
            (type = 'patient' AND patient_unique_id IN (
                SELECT DISTINCT patient_unique_id
                FROM sample_derived
                WHERE sample_unique_id IN (:compositeKeys)
            ))
        )
        GROUP BY attribute_name
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("compositeKeys", compositeKeys)
        .query(ATTR_COUNT_ROW_MAPPER)
        .list();
  }

  @Override
  public List<ClinicalAttributeCount> getClinicalAttributeCountsBySampleListId(
      String sampleListId) {
    String sql =
        """
        WITH target_samples AS (
            SELECT
                sd.sample_unique_id,
                sd.patient_unique_id
            FROM sample_derived AS sd
            INNER JOIN sample_list_list AS sll ON sd.internal_id = sll.sample_id
            INNER JOIN sample_list AS sl ON sll.list_id = sl.list_id
            WHERE sl.stable_id = :sampleListId
        )
        SELECT
            attribute_name,
            cast(count(*) AS Int32)
        FROM clinical_data_derived
        WHERE (
            (type = 'sample' AND sample_unique_id IN (SELECT sample_unique_id FROM target_samples))
            OR
            (type = 'patient' AND patient_unique_id IN (SELECT DISTINCT patient_unique_id FROM target_samples))
        )
        GROUP BY attribute_name
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("sampleListId", sampleListId)
        .query(ATTR_COUNT_ROW_MAPPER)
        .list();
  }
}
