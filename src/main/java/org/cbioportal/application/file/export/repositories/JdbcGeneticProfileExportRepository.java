package org.cbioportal.application.file.export.repositories;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.cbioportal.application.file.model.GeneticProfileDatatypeMetadata;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcGeneticProfileExportRepository implements GeneticProfileRepository {

  private static final RowMapper<GeneticProfileDatatypeMetadata> PROFILE_META_ROW_MAPPER =
      (rs, rowNum) -> {
        GeneticProfileDatatypeMetadata m = new GeneticProfileDatatypeMetadata();
        m.setCancerStudyIdentifier(rs.getString(1)); // 1: cancer_study_identifier
        m.setStableId(rs.getString(2)); // 2: gp.stable_id
        m.setProfileName(rs.getString(3)); // 3: gp.name
        m.setProfileDescription(rs.getString(4)); // 4: gp.description
        m.setGeneticAlterationType(rs.getString(5)); // 5: gp.genetic_alteration_type
        m.setDatatype(rs.getString(6)); // 6: gp.datatype
        m.setGenericAssayType(rs.getString(7)); // 7: gp.generic_assay_type
        m.setShowProfileInAnalysisTab(rs.getBoolean(8)); // 8: gp.show_profile_in_analysis_tab
        float rawPivot = rs.getFloat(9); // 9: gp.pivot_threshold
        m.setPivotThreshold(rs.wasNull() ? null : rawPivot);
        m.setSortOrder(rs.getString(10)); // 10: gp.sort_order
        m.setPatientLevel(rs.getBoolean(11)); // 11: gp.patient_level
        return m;
      };

  private final JdbcClient jdbcClient;

  public JdbcGeneticProfileExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<GeneticProfileDatatypeMetadata> getGeneticProfiles(
      String studyId, Set<String> sampleIds, String geneticAlterationType, String datatype) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                cs.cancer_study_identifier,
                gp.stable_id,
                gp.name,
                gp.description,
                gp.genetic_alteration_type,
                gp.datatype,
                gp.generic_assay_type,
                gp.show_profile_in_analysis_tab,
                gp.pivot_threshold,
                gp.sort_order,
                gp.patient_level
            FROM genetic_profile AS gp
            INNER JOIN cancer_study AS cs ON gp.cancer_study_id = cs.cancer_study_id
            WHERE cs.cancer_study_identifier = :studyId
              AND gp.genetic_alteration_type = :geneticAlterationType
              AND gp.datatype = :datatype
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    params.put("geneticAlterationType", geneticAlterationType);
    params.put("datatype", datatype);

    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          """
           AND gp.genetic_profile_id IN (
               SELECT sp.genetic_profile_id
               FROM sample_profile AS sp
               INNER JOIN sample AS s ON sp.sample_id = s.internal_id
               WHERE s.stable_id IN (:sampleIds)
           )
          """);
      params.put("sampleIds", sampleIds);
    }

    return jdbcClient.sql(sql.toString()).params(params).query(PROFILE_META_ROW_MAPPER).list();
  }
}
