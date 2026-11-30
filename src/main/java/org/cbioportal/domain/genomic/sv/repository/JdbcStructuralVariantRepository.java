package org.cbioportal.domain.genomic.sv.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.sv.StructuralVariant;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcStructuralVariantRepository implements StructuralVariantRepository {

  private static final RowMapper<StructuralVariant> SV_ROW_MAPPER =
      (rs, rowNum) -> {
        String molecularProfileId = rs.getString(1); // 1: genetic_profile.stable_id
        String sampleId = rs.getString(2); // 2: sample.stable_id
        String patientId = rs.getString(3); // 3: patient.stable_id
        String studyId = rs.getString(4); // 4: cancer_study.cancer_study_identifier

        return new StructuralVariant(
            molecularProfileId,
            sampleId,
            patientId,
            studyId,
            StructuralVariant.sampleKey(sampleId, studyId),
            StructuralVariant.patientKey(patientId, studyId),
            getNullableInt(rs, 5), // 5: site1_entrez_gene_id
            rs.getString(6), // 6: site1_hugo_symbol
            rs.getString(7), // 7: site1_ensembl_transcript_id
            rs.getString(8), // 8: site1_contig
            rs.getString(9), // 9: site1_region
            getNullableInt(rs, 10), // 10: site1_region_number
            rs.getString(11), // 11: site1_chromosome
            getNullableLong(rs, 12), // 12: site1_position
            rs.getString(13), // 13: site1_description
            getNullableInt(rs, 14), // 14: site2_entrez_gene_id
            rs.getString(15), // 15: site2_hugo_symbol
            rs.getString(16), // 16: site2_ensembl_transcript_id
            rs.getString(17), // 17: site2_contig
            rs.getString(18), // 18: site2_region
            getNullableInt(rs, 19), // 19: site2_region_number
            rs.getString(20), // 20: site2_chromosome
            getNullableLong(rs, 21), // 21: site2_position
            rs.getString(22), // 22: site2_description
            rs.getString(23), // 23: site2_effect_on_frame
            rs.getString(24), // 24: ncbi_build
            getNullableBoolean(rs, 25), // 25: dna_support
            getNullableBoolean(rs, 26), // 26: rna_support
            getNullableInt(rs, 27), // 27: normal_read_count
            getNullableInt(rs, 28), // 28: tumor_read_count
            getNullableInt(rs, 29), // 29: normal_variant_count
            getNullableInt(rs, 30), // 30: tumor_variant_count
            getNullableInt(rs, 31), // 31: normal_paired_end_read_count
            getNullableInt(rs, 32), // 32: tumor_paired_end_read_count
            getNullableInt(rs, 33), // 33: normal_split_read_count
            getNullableInt(rs, 34), // 34: tumor_split_read_count
            rs.getString(35), // 35: annotation
            rs.getString(36), // 36: breakpoint_type
            rs.getString(37), // 37: connection_type
            rs.getString(38), // 38: event_info
            rs.getString(39), // 39: class
            getNullableLong(rs, 40), // 40: length
            rs.getString(41), // 41: comments
            rs.getString(42), // 42: sv_status
            rs.getString(43), // 43: annotation_json
            rs.getString(44), // 44: driver_filter
            rs.getString(45), // 45: driver_filter_annotation
            rs.getString(46), // 46: driver_tiers_filter
            rs.getString(47) // 47: driver_tiers_filter_annotation
            );
      };

  private static final String SELECT_SV_SQL =
      """
      SELECT
          genetic_profile.stable_id,
          sample.stable_id,
          patient.stable_id,
          cancer_study.cancer_study_identifier,
          structural_variant.site1_entrez_gene_id,
          gene1.hugo_gene_symbol,
          structural_variant.site1_ensembl_transcript_id,
          structural_variant.site1_contig,
          structural_variant.site1_region,
          structural_variant.site1_region_number,
          structural_variant.site1_chromosome,
          structural_variant.site1_position,
          structural_variant.site1_description,
          structural_variant.site2_entrez_gene_id,
          gene2.hugo_gene_symbol,
          structural_variant.site2_ensembl_transcript_id,
          structural_variant.site2_contig,
          structural_variant.site2_region,
          structural_variant.site2_region_number,
          structural_variant.site2_chromosome,
          structural_variant.site2_position,
          structural_variant.site2_description,
          structural_variant.site2_effect_on_frame,
          structural_variant.ncbi_build,
          structural_variant.dna_support,
          structural_variant.rna_support,
          structural_variant.normal_read_count,
          structural_variant.tumor_read_count,
          structural_variant.normal_variant_count,
          structural_variant.tumor_variant_count,
          structural_variant.normal_paired_end_read_count,
          structural_variant.tumor_paired_end_read_count,
          structural_variant.normal_split_read_count,
          structural_variant.tumor_split_read_count,
          structural_variant.annotation,
          structural_variant.breakpoint_type,
          structural_variant.connection_type,
          structural_variant.event_info,
          structural_variant.class,
          structural_variant.length,
          structural_variant.comments,
          structural_variant.sv_status,
          structural_variant.annotation_json,
          alteration_driver_annotation.driver_filter,
          alteration_driver_annotation.driver_filter_annotation,
          alteration_driver_annotation.driver_tiers_filter,
          alteration_driver_annotation.driver_tiers_filter_annotation
      FROM structural_variant
      INNER JOIN genetic_profile
          ON structural_variant.genetic_profile_id = genetic_profile.genetic_profile_id
      LEFT JOIN gene AS gene1
          ON structural_variant.site1_entrez_gene_id = gene1.entrez_gene_id
      LEFT JOIN gene AS gene2
          ON structural_variant.site2_entrez_gene_id = gene2.entrez_gene_id
      INNER JOIN sample ON structural_variant.sample_id = sample.internal_id
      INNER JOIN patient ON sample.patient_id = patient.internal_id
      INNER JOIN cancer_study
          ON patient.cancer_study_id = cancer_study.cancer_study_id
         AND genetic_profile.cancer_study_id = cancer_study.cancer_study_id
      LEFT JOIN alteration_driver_annotation
          ON structural_variant.genetic_profile_id = alteration_driver_annotation.genetic_profile_id
         AND structural_variant.sample_id = alteration_driver_annotation.sample_id
         AND structural_variant.internal_id = alteration_driver_annotation.alteration_event_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcStructuralVariantRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<StructuralVariant> fetchStructuralVariants(
      Collection<String> molecularProfileIds,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return List.of();
    }
    Map<String, Object> params = new LinkedHashMap<>();
    String sql = buildQuerySql(molecularProfileIds, sampleIds, entrezGeneIds, params);
    return jdbcClient.sql(sql).params(params).query(SV_ROW_MAPPER).list();
  }

  @Override
  public Stream<StructuralVariant> streamStructuralVariants(
      Collection<String> molecularProfileIds,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return Stream.empty();
    }
    Map<String, Object> params = new LinkedHashMap<>();
    String sql = buildQuerySql(molecularProfileIds, sampleIds, entrezGeneIds, params);
    return jdbcClient.sql(sql).params(params).query(SV_ROW_MAPPER).stream();
  }

  private static String buildQuerySql(
      Collection<String> molecularProfileIds,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Map<String, Object> params) {
    StringBuilder sql = new StringBuilder(SELECT_SV_SQL);
    List<String> predicates = new ArrayList<>(3);

    Set<String> distinctProfiles = new LinkedHashSet<>(molecularProfileIds);
    params.put("molecularProfileIds", distinctProfiles);
    predicates.add("genetic_profile.stable_id IN (:molecularProfileIds)");

    if (sampleIds != null && !sampleIds.isEmpty()) {
      params.put("sampleIds", new LinkedHashSet<>(sampleIds));
      predicates.add("sample.stable_id IN (:sampleIds)");
    }

    if (entrezGeneIds != null && !entrezGeneIds.isEmpty()) {
      params.put("entrezGeneIds", entrezGeneIds);
      predicates.add(
          "(structural_variant.site1_entrez_gene_id IN (:entrezGeneIds) "
              + "OR structural_variant.site2_entrez_gene_id IN (:entrezGeneIds))");
    }

    sql.append(" WHERE ")
        .append(String.join(" AND ", predicates))
        .append(" ORDER BY gene1.hugo_gene_symbol ASC, gene2.hugo_gene_symbol ASC");
    return sql.toString();
  }

  private static Integer getNullableInt(ResultSet rs, int index) throws SQLException {
    int val = rs.getInt(index);
    return rs.wasNull() ? null : val;
  }

  private static Long getNullableLong(ResultSet rs, int index) throws SQLException {
    long val = rs.getLong(index);
    return rs.wasNull() ? null : val;
  }

  private static Boolean getNullableBoolean(ResultSet rs, int index) throws SQLException {
    boolean val = rs.getBoolean(index);
    return rs.wasNull() ? null : val;
  }
}
