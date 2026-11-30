package org.cbioportal.application.file.export.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.CnaSegment;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcCnaSegmentExportRepository implements CnaSegmentRepository {

  private static final RowMapper<CnaSegment> CNA_SEGMENT_ROW_MAPPER =
      (rs, rowNum) -> {
        CnaSegment seg = new CnaSegment();
        seg.setSampleId(rs.getString(1)); // 1: s.stable_id
        seg.setChr(rs.getString(2)); // 2: cns.chr
        seg.setStart(getNullableInt(rs, 3)); // 3: cns.start
        seg.setEnd(getNullableInt(rs, 4)); // 4: cns.end
        seg.setNumProbes(getNullableInt(rs, 5)); // 5: cns.num_probes
        double rawMean = rs.getDouble(6); // 6: cns.segment_mean
        seg.setSegmentMean(rs.wasNull() ? null : rawMean);
        return seg;
      };

  private final JdbcClient jdbcClient;

  public JdbcCnaSegmentExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public CloseableIterator<CnaSegment> getCnaSegments(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                s.stable_id,
                cns.chr,
                cns.start,
                cns.end,
                cns.num_probes,
                cns.segment_mean
            FROM copy_number_seg AS cns
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cns.cancer_study_id
            INNER JOIN sample AS s ON s.internal_id = cns.sample_id
            WHERE cs.cancer_study_identifier = :studyId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }

    Stream<CnaSegment> stream =
        jdbcClient.sql(sql.toString()).params(params).query(CNA_SEGMENT_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  @Override
  public boolean hasCnaSegments(String studyId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT count() > 0
            FROM copy_number_seg AS cns
            INNER JOIN cancer_study AS cs ON cs.cancer_study_id = cns.cancer_study_id
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(
          " INNER JOIN sample AS s ON s.internal_id = cns.sample_id AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }
    sql.append(" WHERE cs.cancer_study_identifier = :studyId");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> rs.getBoolean(1))
        .single();
  }

  private static Integer getNullableInt(ResultSet rs, int idx) throws SQLException {
    int val = rs.getInt(idx);
    return rs.wasNull() ? null : val;
  }
}
