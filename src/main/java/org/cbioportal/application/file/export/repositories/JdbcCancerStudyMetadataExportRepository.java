package org.cbioportal.application.file.export.repositories;

import java.util.List;
import org.cbioportal.application.file.model.CancerStudyMetadata;
import org.cbioportal.application.file.model.CancerType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcCancerStudyMetadataExportRepository implements CancerStudyMetadataRepository {

  private static final RowMapper<CancerStudyMetadata> STUDY_METADATA_ROW_MAPPER =
      (rs, rowNum) -> {
        CancerStudyMetadata m = new CancerStudyMetadata();
        m.setTypeOfCancer(rs.getString(1)); // 1: type_of_cancer_id
        m.setCancerStudyIdentifier(rs.getString(2)); // 2: cancer_study_identifier
        m.setName(rs.getString(3)); // 3: name
        m.setDescription(rs.getString(4)); // 4: description
        m.setCitation(rs.getString(5)); // 5: citation
        m.setPmid(rs.getString(6)); // 6: pmid
        m.setGroups(rs.getString(7)); // 7: groups
        m.setReferenceGenome(rs.getString(8)); // 8: rg.name
        return m;
      };

  private static final RowMapper<CancerType> CANCER_TYPE_ROW_MAPPER =
      (rs, rowNum) -> {
        CancerType ct = new CancerType();
        ct.setTypeOfCancerId(rs.getString(1)); // 1: typeOfCancerId
        ct.setName(rs.getString(2)); // 2: name
        ct.setDedicatedColor(rs.getString(3)); // 3: dedicatedColor
        ct.setShortName(rs.getString(4)); // 4: shortName
        ct.setParent(rs.getString(5)); // 5: parent
        return ct;
      };

  private final JdbcClient jdbcClient;

  public JdbcCancerStudyMetadataExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public CancerStudyMetadata getCancerStudyMetadata(String studyId) {
    String sql =
        """
        SELECT
            cs.type_of_cancer_id,
            cs.cancer_study_identifier,
            cs.name,
            cs.description,
            cs.citation,
            cs.pmid,
            cs.`groups`,
            rg.name
        FROM cancer_study AS cs
        INNER JOIN reference_genome AS rg ON rg.reference_genome_id = cs.reference_genome_id
        WHERE cs.cancer_study_identifier = :studyId
        LIMIT 1
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient
        .sql(sql)
        .param("studyId", studyId)
        .query(STUDY_METADATA_ROW_MAPPER)
        .optional()
        .orElse(null);
  }

  @Override
  public List<CancerType> getCancerTypeHierarchy(String studyId) {
    String sql =
        """
        WITH RECURSIVE cancer_type_hierarchy AS (
            SELECT
                ct.type_of_cancer_id AS typeOfCancerId,
                ct.name AS name,
                ct.dedicated_color AS dedicatedColor,
                ct.short_name AS shortName,
                ct.parent AS parent
            FROM cancer_study AS cs
            INNER JOIN type_of_cancer AS ct ON ct.type_of_cancer_id = cs.type_of_cancer_id
            WHERE cs.cancer_study_identifier = :studyId
            UNION ALL
            SELECT
                parent_ct.type_of_cancer_id AS typeOfCancerId,
                parent_ct.name AS name,
                parent_ct.dedicated_color AS dedicatedColor,
                parent_ct.short_name AS shortName,
                parent_ct.parent AS parent
            FROM type_of_cancer AS parent_ct
            INNER JOIN cancer_type_hierarchy AS cth ON cth.parent = parent_ct.type_of_cancer_id
        )
        SELECT
            typeOfCancerId,
            name,
            dedicatedColor,
            shortName,
            parent
        FROM cancer_type_hierarchy
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(CANCER_TYPE_ROW_MAPPER).list();
  }
}
