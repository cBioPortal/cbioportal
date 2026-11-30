package org.cbioportal.application.file.export.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.StructuralVariant;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcSVExportRepository implements SVRepository {

  private static final RowMapper<StructuralVariant> SV_EXPORT_ROW_MAPPER =
      (rs, rowNum) -> {
        StructuralVariant sv = new StructuralVariant();
        sv.setSampleId(rs.getString(1)); // 1: sampleId
        sv.setSite1EntrezGeneId(getNullableInt(rs, 2)); // 2: site1EntrezGeneId
        sv.setSite1HugoSymbol(rs.getString(3)); // 3: site1HugoSymbol
        sv.setSite1EnsemblTranscriptId(rs.getString(4)); // 4: site1EnsemblTranscriptId
        sv.setSite1Chromosome(rs.getString(5)); // 5: site1Chromosome
        sv.setSite1Region(rs.getString(6)); // 6: site1Region
        sv.setSite1RegionNumber(getNullableInt(rs, 7)); // 7: site1RegionNumber
        sv.setSite1Contig(rs.getString(8)); // 8: site1Contig
        sv.setSite1Position(getNullableInt(rs, 9)); // 9: site1Position
        sv.setSite1Description(rs.getString(10)); // 10: site1Description
        sv.setSite2EntrezGeneId(getNullableInt(rs, 11)); // 11: site2EntrezGeneId
        sv.setSite2HugoSymbol(rs.getString(12)); // 12: site2HugoSymbol
        sv.setSite2EnsemblTranscriptId(rs.getString(13)); // 13: site2EnsemblTranscriptId
        sv.setSite2Chromosome(rs.getString(14)); // 14: site2Chromosome
        sv.setSite2Region(rs.getString(15)); // 15: site2Region
        sv.setSite2RegionNumber(getNullableInt(rs, 16)); // 16: site2RegionNumber
        sv.setSite2Contig(rs.getString(17)); // 17: site2Contig
        sv.setSite2Position(getNullableInt(rs, 18)); // 18: site2Position
        sv.setSite2Description(rs.getString(19)); // 19: site2Description
        sv.setSite2EffectOnFrame(rs.getString(20)); // 20: site2EffectOnFrame
        sv.setNcbiBuild(rs.getString(21)); // 21: ncbiBuild
        sv.setDnaSupport(rs.getString(22)); // 22: dnaSupport
        sv.setRnaSupport(rs.getString(23)); // 23: rnaSupport
        sv.setNormalReadCount(getNullableInt(rs, 24)); // 24: normalReadCount
        sv.setTumorReadCount(getNullableInt(rs, 25)); // 25: tumorReadCount
        sv.setNormalVariantCount(getNullableInt(rs, 26)); // 26: normalVariantCount
        sv.setTumorVariantCount(getNullableInt(rs, 27)); // 27: tumorVariantCount
        sv.setNormalPairedEndReadCount(getNullableInt(rs, 28)); // 28: normalPairedEndReadCount
        sv.setTumorPairedEndReadCount(getNullableInt(rs, 29)); // 29: tumorPairedEndReadCount
        sv.setNormalSplitReadCount(getNullableInt(rs, 30)); // 30: normalSplitReadCount
        sv.setTumorSplitReadCount(getNullableInt(rs, 31)); // 31: tumorSplitReadCount
        sv.setAnnotation(rs.getString(32)); // 32: annotation
        sv.setBreakpointType(rs.getString(33)); // 33: breakpointType
        sv.setConnectionType(rs.getString(34)); // 34: connectionType
        sv.setEventInfo(rs.getString(35)); // 35: eventInfo
        sv.setStructuralVariantClass(rs.getString(36)); // 36: structuralVariantClass
        sv.setLength(getNullableInt(rs, 37)); // 37: length
        sv.setComments(rs.getString(38)); // 38: comments
        sv.setSvStatus(rs.getString(39)); // 39: svStatus
        return sv;
      };

  private final JdbcClient jdbcClient;

  public JdbcSVExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public CloseableIterator<StructuralVariant> getStructuralVariants(
      String molecularProfileStableId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                s.stable_id,
                sv.site1_entrez_gene_id,
                g1.hugo_gene_symbol,
                sv.site1_ensembl_transcript_id,
                sv.site1_chromosome,
                sv.site1_region,
                sv.site1_region_number,
                sv.site1_contig,
                sv.site1_position,
                sv.site1_description,
                sv.site2_entrez_gene_id,
                g2.hugo_gene_symbol,
                sv.site2_ensembl_transcript_id,
                sv.site2_chromosome,
                sv.site2_region,
                sv.site2_region_number,
                sv.site2_contig,
                sv.site2_position,
                sv.site2_description,
                sv.site2_effect_on_frame,
                sv.ncbi_build,
                sv.dna_support,
                sv.rna_support,
                sv.normal_read_count,
                sv.tumor_read_count,
                sv.normal_variant_count,
                sv.tumor_variant_count,
                sv.normal_paired_end_read_count,
                sv.tumor_paired_end_read_count,
                sv.normal_split_read_count,
                sv.tumor_split_read_count,
                sv.annotation,
                sv.breakpoint_type,
                sv.connection_type,
                sv.event_info,
                sv.class,
                sv.length,
                sv.comments,
                sv.sv_status
            FROM structural_variant AS sv
            INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = sv.genetic_profile_id
            INNER JOIN sample AS s ON s.internal_id = sv.sample_id
            LEFT JOIN gene AS g1 ON g1.entrez_gene_id = sv.site1_entrez_gene_id
            LEFT JOIN gene AS g2 ON g2.entrez_gene_id = sv.site2_entrez_gene_id
            WHERE gp.stable_id = :molecularProfileStableId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("molecularProfileStableId", molecularProfileStableId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }

    Stream<StructuralVariant> stream =
        jdbcClient.sql(sql.toString()).params(params).query(SV_EXPORT_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  private static Integer getNullableInt(ResultSet rs, int idx) throws SQLException {
    int val = rs.getInt(idx);
    return rs.wasNull() ? null : val;
  }
}
