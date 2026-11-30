package org.cbioportal.application.file.export.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.application.file.model.MafRecord;
import org.cbioportal.application.file.utils.CloseableIterator;
import org.cbioportal.application.file.utils.StreamCloseableIterator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

public class JdbcMafRecordExportRepository implements MafRecordRepository {

  private static final RowMapper<MafRecord> MAF_RECORD_ROW_MAPPER =
      (rs, rowNum) -> {
        MafRecord r = new MafRecord();
        r.setEntrezGeneId(rs.getString(1)); // 1: g.entrez_gene_id
        r.setCenter(rs.getString(2)); // 2: m.center
        r.setHugoSymbol(rs.getString(3)); // 3: g.hugo_gene_symbol
        r.setNcbiBuild(rs.getString(4)); // 4: me.ncbi_build
        r.setChromosome(rs.getString(5)); // 5: me.chr
        r.setStartPosition(getNullableLong(rs, 6)); // 6: me.start_position
        r.setEndPosition(getNullableLong(rs, 7)); // 7: me.end_position
        r.setStrand(rs.getString(8)); // 8: me.strand
        r.setVariantClassification(rs.getString(9)); // 9: me.mutation_type
        r.setVariantType(rs.getString(10)); // 10: me.variant_type
        r.setReferenceAllele(rs.getString(11)); // 11: me.reference_allele
        r.setTumorSeqAllele1(rs.getString(12)); // 12: m.tumor_seq_allele1
        r.setTumorSeqAllele2(rs.getString(13)); // 13: m.tumor_seq_allele2
        r.setDbSnpRs(rs.getString(14)); // 14: me.db_snp_rs
        r.setDbSnpValStatus(rs.getString(15)); // 15: me.db_snp_val_status
        r.setHgvspShort(rs.getString(16)); // 16: hgvspShort
        r.setTumorSampleBarcode(rs.getString(17)); // 17: s.stable_id
        r.setMatchedNormSampleBarcode(rs.getString(18)); // 18: m.matched_norm_sample_barcode
        r.setMatchNormSeqAllele1(rs.getString(19)); // 19: m.match_norm_seq_allele1
        r.setMatchNormSeqAllele2(rs.getString(20)); // 20: m.match_norm_seq_allele2
        r.setTumorValidationAllele1(rs.getString(21)); // 21: m.tumor_validation_allele1
        r.setTumorValidationAllele2(rs.getString(22)); // 22: m.tumor_validation_allele2
        r.setMatchNormValidationAllele1(rs.getString(23)); // 23: m.match_norm_validation_allele1
        r.setMatchNormValidationAllele2(rs.getString(24)); // 24: m.match_norm_validation_allele2
        r.setVerificationStatus(rs.getString(25)); // 25: m.verification_status
        r.setValidationStatus(rs.getString(26)); // 26: m.validation_status
        r.setMutationStatus(rs.getString(27)); // 27: m.mutation_status
        r.setSequencingPhase(rs.getString(28)); // 28: m.sequencing_phase
        r.setSequenceSource(rs.getString(29)); // 29: m.sequence_source
        r.setValidationMethod(rs.getString(30)); // 30: m.validation_method
        r.setScore(rs.getString(31)); // 31: m.score
        r.setBamFile(rs.getString(32)); // 32: m.bam_file
        r.setSequencer(rs.getString(33)); // 33: m.sequencer
        r.settAltCount(getNullableInt(rs, 34)); // 34: m.tumor_alt_count
        r.settRefCount(getNullableInt(rs, 35)); // 35: m.tumor_ref_count
        r.setnAltCount(getNullableInt(rs, 36)); // 36: m.normal_alt_count
        r.setnRefCount(getNullableInt(rs, 37)); // 37: m.normal_ref_count
        return r;
      };

  private final JdbcClient jdbcClient;

  public JdbcMafRecordExportRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public CloseableIterator<MafRecord> getMafRecords(
      String molecularProfileStableId, Set<String> sampleIds) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                g.entrez_gene_id,
                m.center,
                g.hugo_gene_symbol,
                me.ncbi_build,
                me.chr,
                me.start_position,
                me.end_position,
                me.strand,
                me.mutation_type,
                me.variant_type,
                me.reference_allele,
                m.tumor_seq_allele1,
                m.tumor_seq_allele2,
                me.db_snp_rs,
                me.db_snp_val_status,
                CASE
                    WHEN trim(me.protein_change) IN ('', 'MUTATED') THEN NULL
                    ELSE concat('p.', me.protein_change)
                END AS hgvspShort,
                s.stable_id,
                m.matched_norm_sample_barcode,
                m.match_norm_seq_allele1,
                m.match_norm_seq_allele2,
                m.tumor_validation_allele1,
                m.tumor_validation_allele2,
                m.match_norm_validation_allele1,
                m.match_norm_validation_allele2,
                m.verification_status,
                m.validation_status,
                m.mutation_status,
                m.sequencing_phase,
                m.sequence_source,
                m.validation_method,
                m.score,
                m.bam_file,
                m.sequencer,
                m.tumor_alt_count,
                m.tumor_ref_count,
                m.normal_alt_count,
                m.normal_ref_count
            FROM mutation AS m
            INNER JOIN genetic_profile AS gp ON gp.genetic_profile_id = m.genetic_profile_id
            INNER JOIN sample AS s ON s.internal_id = m.sample_id
            INNER JOIN gene AS g ON g.entrez_gene_id = m.entrez_gene_id
            INNER JOIN mutation_event AS me ON me.mutation_event_id = m.mutation_event_id
            WHERE gp.stable_id = :molecularProfileStableId
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("molecularProfileStableId", molecularProfileStableId);
    if (sampleIds != null && !sampleIds.isEmpty()) {
      sql.append(" AND s.stable_id IN (:sampleIds)");
      params.put("sampleIds", sampleIds);
    }

    Stream<MafRecord> stream =
        jdbcClient.sql(sql.toString()).params(params).query(MAF_RECORD_ROW_MAPPER).stream();
    return new StreamCloseableIterator<>(stream);
  }

  private static Integer getNullableInt(ResultSet rs, int idx) throws SQLException {
    int val = rs.getInt(idx);
    return rs.wasNull() ? null : val;
  }

  private static Long getNullableLong(ResultSet rs, int idx) throws SQLException {
    long val = rs.getLong(idx);
    return rs.wasNull() ? null : val;
  }
}
