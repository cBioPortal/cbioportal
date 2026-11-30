package org.cbioportal.application.file.export.repositories;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.cbioportal.application.file.model.CaseListMetadata;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcCaseListMetadataExportRepository implements CaseListMetadataRepository {

  private final JdbcClient jdbcClient;

  public JdbcCaseListMetadataExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<CaseListMetadata> getCaseListsMetadata(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                sl.list_id,
                cs.cancer_study_identifier,
                sl.stable_id,
                sl.name,
                sl.description,
                s.stable_id
            FROM sample_list AS sl
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = sl.cancer_study_id
            INNER JOIN sample_list_list AS sll ON sll.list_id = sl.list_id
            INNER JOIN sample AS s ON s.internal_id = sll.sample_id
            WHERE cs.cancer_study_identifier = :studyId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }

    Map<Integer, CaseListMetadata> byListId = new LinkedHashMap<>();

    jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(
            (rs, rowNum) -> {
              int listId = rs.getInt(1); // 1: list_id
              String cStudyId = rs.getString(2); // 2: cancer_study_identifier
              String stableId = rs.getString(3); // 3: sl.stable_id
              String name = rs.getString(4); // 4: sl.name
              String desc = rs.getString(5); // 5: sl.description
              String sampleId = rs.getString(6); // 6: s.stable_id

              CaseListMetadata meta =
                  byListId.computeIfAbsent(
                      listId,
                      k -> {
                        CaseListMetadata m = new CaseListMetadata();
                        m.setCancerStudyIdentifier(cStudyId);
                        m.setStableId(stableId);
                        m.setName(name);
                        m.setDescription(desc);
                        m.setSampleIds(new TreeSet<>());
                        return m;
                      });
              if (sampleId != null) {
                meta.getSampleIds().add(sampleId);
              }
              return null;
            })
        .list();

    return new ArrayList<>(byListId.values());
  }
}
