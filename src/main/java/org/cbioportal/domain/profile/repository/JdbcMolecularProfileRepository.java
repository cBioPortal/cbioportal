package org.cbioportal.domain.profile.repository;

import java.sql.Timestamp;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.profile.AlterationType;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.profile.MolecularProfileSortField;
import org.cbioportal.domain.profile.ProfileDatatype;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMolecularProfileRepository implements MolecularProfileRepository {

  private static final RowMapper<MolecularProfile> ID_ROW_MAPPER =
      (rs, rowNum) ->
          MolecularProfile.idOnly(
              rs.getInt(1), // 1: genetic_profile_id
              rs.getString(2), // 2: stable_id
              rs.getInt(3), // 3: cancer_study_id
              rs.getString(4) // 4: cancer_study_identifier
              );

  private static final RowMapper<MolecularProfile> SUMMARY_ROW_MAPPER =
      (rs, rowNum) -> {
        double rawPivot = rs.getDouble(10); // 10: pivot_threshold
        Double pivotThreshold = rs.wasNull() ? null : rawPivot;
        return new MolecularProfile(
            rs.getInt(1), // 1: genetic_profile_id
            rs.getString(2), // 2: stable_id
            rs.getInt(3), // 3: cancer_study_id
            rs.getString(4), // 4: cancer_study_identifier
            AlterationType.fromString(rs.getString(5)), // 5: genetic_alteration_type
            ProfileDatatype.fromString(rs.getString(6)), // 6: datatype
            rs.getString(7), // 7: name
            rs.getString(8), // 8: description
            rs.getBoolean(9), // 9: show_profile_in_analysis_tab
            pivotThreshold, // 10: pivot_threshold
            rs.getInt(11), // 11: sort_order
            rs.getString(12), // 12: generic_assay_type
            rs.getBoolean(13), // 13: patient_level
            null);
      };

  private static final RowMapper<MolecularProfile> DETAILED_ROW_MAPPER =
      (rs, rowNum) -> {
        double rawPivot = rs.getDouble(10); // 10: pivot_threshold
        Double pivotThreshold = rs.wasNull() ? null : rawPivot;
        Timestamp importTs = rs.getTimestamp(22); // 22: cs.import_date
        CancerStudyMetadata studyMeta =
            CancerStudyMetadata.summary(
                rs.getInt(3), // 3: cancer_study_id
                rs.getString(4), // 4: cancer_study_identifier
                rs.getString(14), // 14: cs.type_of_cancer_id
                rs.getString(15), // 15: cs.name
                rs.getString(16), // 16: cs.description
                rs.getBoolean(17), // 17: cs.public
                rs.getString(18), // 18: cs.pmid
                rs.getString(19), // 19: cs.citation
                rs.getString(20), // 20: cs.groups
                rs.getInt(21), // 21: cs.status
                importTs != null ? new Date(importTs.getTime()) : null,
                0,
                rs.getString(23) // 23: reference_genome.name
                );

        return new MolecularProfile(
            rs.getInt(1), // 1: genetic_profile_id
            rs.getString(2), // 2: stable_id
            rs.getInt(3), // 3: cancer_study_id
            rs.getString(4), // 4: cancer_study_identifier
            AlterationType.fromString(rs.getString(5)), // 5: genetic_alteration_type
            ProfileDatatype.fromString(rs.getString(6)), // 6: datatype
            rs.getString(7), // 7: name
            rs.getString(8), // 8: description
            rs.getBoolean(9), // 9: show_profile_in_analysis_tab
            pivotThreshold, // 10: pivot_threshold
            rs.getInt(11), // 11: sort_order
            rs.getString(12), // 12: generic_assay_type
            rs.getBoolean(13), // 13: patient_level
            studyMeta);
      };

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final String SELECT_ID_COLUMNS =
      """
      SELECT
          genetic_profile.genetic_profile_id,
          genetic_profile.stable_id,
          genetic_profile.cancer_study_id,
          cancer_study.cancer_study_identifier
      FROM genetic_profile
      INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private static final String SELECT_SUMMARY_COLUMNS =
      """
      SELECT
          genetic_profile.genetic_profile_id,
          genetic_profile.stable_id,
          genetic_profile.cancer_study_id,
          cancer_study.cancer_study_identifier,
          genetic_profile.genetic_alteration_type,
          genetic_profile.datatype,
          genetic_profile.name,
          genetic_profile.description,
          genetic_profile.show_profile_in_analysis_tab,
          genetic_profile.pivot_threshold,
          genetic_profile.sort_order,
          genetic_profile.generic_assay_type,
          genetic_profile.patient_level
      FROM genetic_profile
      INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private static final String SELECT_DETAILED_COLUMNS =
      """
      SELECT
          genetic_profile.genetic_profile_id,
          genetic_profile.stable_id,
          genetic_profile.cancer_study_id,
          cancer_study.cancer_study_identifier,
          genetic_profile.genetic_alteration_type,
          genetic_profile.datatype,
          genetic_profile.name,
          genetic_profile.description,
          genetic_profile.show_profile_in_analysis_tab,
          genetic_profile.pivot_threshold,
          genetic_profile.sort_order,
          genetic_profile.generic_assay_type,
          genetic_profile.patient_level,
          cancer_study.type_of_cancer_id,
          cancer_study.name,
          cancer_study.description,
          cancer_study.public,
          cancer_study.pmid,
          cancer_study.citation,
          cancer_study.groups,
          cancer_study.status,
          cancer_study.import_date,
          reference_genome.name
      FROM genetic_profile
      INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
      INNER JOIN reference_genome ON cancer_study.reference_genome_id = reference_genome.reference_genome_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcMolecularProfileRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Optional<MolecularProfile> getMolecularProfile(
      String molecularProfileId, ProjectionType projection) {
    String sql =
        selectPrefix(projection)
            + " WHERE genetic_profile.stable_id = :molecularProfileId LIMIT 1 SETTINGS use_query_cache = 1";
    return jdbcClient
        .sql(sql)
        .param("molecularProfileId", molecularProfileId)
        .query(rowMapperFor(projection))
        .optional();
  }

  @Override
  public List<MolecularProfile> getMolecularProfiles(
      Collection<String> molecularProfileIds, ProjectionType projection) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return List.of();
    }
    String sql =
        selectPrefix(projection)
            + " WHERE genetic_profile.stable_id IN (:molecularProfileIds)"
            + " ORDER BY genetic_profile.stable_id ASC SETTINGS use_query_cache = 1";
    return jdbcClient
        .sql(sql)
        .param("molecularProfileIds", molecularProfileIds)
        .query(rowMapperFor(projection))
        .list();
  }

  @Override
  public CountMeta getMetaMolecularProfiles(Collection<String> molecularProfileIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return new CountMeta(0L);
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM genetic_profile
        WHERE genetic_profile.stable_id IN (:molecularProfileIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("molecularProfileIds", molecularProfileIds)
        .query(COUNT_META_ROW_MAPPER)
        .single();
  }

  @Override
  public List<MolecularProfile> getAllMolecularProfilesInStudies(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (studyIds != null && studyIds.isEmpty()) {
      return List.of();
    }
    StringBuilder sql = new StringBuilder(selectPrefix(projection));
    Map<String, Object> params = new LinkedHashMap<>();

    if (studyIds != null) {
      sql.append(" WHERE cancer_study.cancer_study_identifier IN (:studyIds)");
      params.put("studyIds", studyIds);
    }

    if (sortBy != null && !sortBy.isBlank() && projection != ProjectionType.ID) {
      String safeCol = MolecularProfileSortField.resolveSqlColumnOrDefault(sortBy);
      String safeDir = "DESC".equalsIgnoreCase(direction) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeCol).append(' ').append(safeDir);
    } else {
      sql.append(" ORDER BY genetic_profile.stable_id ASC");
    }

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(rowMapperFor(projection)).list();
  }

  @Override
  public CountMeta getMetaMolecularProfilesInStudies(Collection<String> studyIds) {
    if (studyIds != null && studyIds.isEmpty()) {
      return new CountMeta(0L);
    }
    if (studyIds == null) {
      String sql = "SELECT COUNT(*) FROM genetic_profile SETTINGS use_query_cache = 1";
      return jdbcClient.sql(sql).query(COUNT_META_ROW_MAPPER).single();
    }
    String sql =
        """
        SELECT COUNT(*)
        FROM genetic_profile
        INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier IN (:studyIds)
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyIds", studyIds).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public List<MolecularProfile> getMolecularProfilesReferredBy(
      String referringMolecularProfileId, ProjectionType projection) {
    String sql =
        selectPrefix(projection)
            + """
             WHERE genetic_profile.genetic_profile_id IN (
                 SELECT referred_genetic_profile_id
                 FROM genetic_profile_link
                 INNER JOIN genetic_profile AS ref_gp
                     ON genetic_profile_link.referring_genetic_profile_id = ref_gp.genetic_profile_id
                 WHERE ref_gp.stable_id = :referringMolecularProfileId
             )
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("referringMolecularProfileId", referringMolecularProfileId)
        .query(rowMapperFor(projection))
        .list();
  }

  @Override
  public List<MolecularProfile> getMolecularProfilesReferringTo(
      String referredMolecularProfileId, ProjectionType projection) {
    String sql =
        selectPrefix(projection)
            + """
             WHERE genetic_profile.genetic_profile_id IN (
                 SELECT referring_genetic_profile_id
                 FROM genetic_profile_link
                 INNER JOIN genetic_profile AS ref_gp
                     ON genetic_profile_link.referred_genetic_profile_id = ref_gp.genetic_profile_id
                 WHERE ref_gp.stable_id = :referredMolecularProfileId
             )
             SETTINGS use_query_cache = 1
             """;
    return jdbcClient
        .sql(sql)
        .param("referredMolecularProfileId", referredMolecularProfileId)
        .query(rowMapperFor(projection))
        .list();
  }

  @Override
  public Map<String, String> getAllMolecularProfileIdToStudyIdMap() {
    String sql =
        """
        SELECT
            genetic_profile.stable_id,
            cancer_study.cancer_study_identifier
        FROM genetic_profile
        INNER JOIN cancer_study ON genetic_profile.cancer_study_id = cancer_study.cancer_study_id
        SETTINGS use_query_cache = 1
        """;
    Map<String, String> map = new LinkedHashMap<>();
    jdbcClient
        .sql(sql)
        .query(
            (rs, rowNum) -> {
              map.put(rs.getString(1), rs.getString(2)); // 1: stable_id, 2: cancer_study_identifier
              return null;
            })
        .list();
    return Map.copyOf(map);
  }

  private static String selectPrefix(ProjectionType projection) {
    return switch (projection) {
      case ID -> SELECT_ID_COLUMNS;
      case DETAILED -> SELECT_DETAILED_COLUMNS;
      case SUMMARY, META -> SELECT_SUMMARY_COLUMNS;
    };
  }

  private static RowMapper<MolecularProfile> rowMapperFor(ProjectionType projection) {
    return switch (projection) {
      case ID -> ID_ROW_MAPPER;
      case DETAILED -> DETAILED_ROW_MAPPER;
      case SUMMARY, META -> SUMMARY_ROW_MAPPER;
    };
  }
}
