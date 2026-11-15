package org.cbioportal.domain.genomic.mutation.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.StringDeduplicator;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.genomic.mutation.AlleleSpecificCopyNumber;
import org.cbioportal.domain.genomic.mutation.Mutation;
import org.cbioportal.domain.genomic.mutation.MutationMeta;
import org.cbioportal.domain.genomic.mutation.MutationQueryOptions;
import org.cbioportal.domain.genomic.mutation.MutationSortField;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMutationRepository implements MutationRepository {

  private static final RowMapper<Mutation> ID_ROW_MAPPER =
      (rs, rowNum) ->
          Mutation.idOnly(
              rs.getString(1), // 1: genetic_profile.stable_id
              rs.getString(2), // 2: sample.stable_id
              rs.getString(3), // 3: patient.stable_id
              rs.getInt(4), // 4: mutation.entrez_gene_id
              rs.getString(5) // 5: cancer_study.cancer_study_identifier
              );

  private static final RowMapper<Mutation> STREAMING_SUMMARY_ROW_MAPPER =
      (rs, rowNum) -> mapSummaryOrDetailedRow(rs, false, null);

  private static final RowMapper<Mutation> STREAMING_DETAILED_ROW_MAPPER =
      (rs, rowNum) -> mapSummaryOrDetailedRow(rs, true, null);

  private static final RowMapper<MutationMeta> META_ROW_MAPPER =
      (rs, rowNum) ->
          new MutationMeta(
              rs.getLong(1), // 1: COUNT(*)
              rs.getLong(2) // 2: COUNT(DISTINCT mutation.sample_id)
              );

  private static final String FROM_BASE_SQL =
      """
      FROM mutation
      INNER JOIN genetic_profile ON mutation.genetic_profile_id = genetic_profile.genetic_profile_id
      INNER JOIN sample ON mutation.sample_id = sample.internal_id
      INNER JOIN patient ON sample.patient_id = patient.internal_id
      INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
      LEFT JOIN alteration_driver_annotation
          ON mutation.genetic_profile_id = alteration_driver_annotation.genetic_profile_id
         AND mutation.sample_id = alteration_driver_annotation.sample_id
         AND mutation.mutation_event_id = alteration_driver_annotation.alteration_event_id
      """;

  private static final String SELECT_ID_SQL =
      """
      SELECT
          genetic_profile.stable_id,
          sample.stable_id,
          patient.stable_id,
          mutation.entrez_gene_id,
          cancer_study.cancer_study_identifier
      """
          + FROM_BASE_SQL;

  private static final String SELECT_SUMMARY_COLUMNS =
      """
      SELECT
          genetic_profile.stable_id,
          sample.stable_id,
          patient.stable_id,
          mutation.entrez_gene_id,
          cancer_study.cancer_study_identifier,
          mutation.center,
          mutation.mutation_status,
          mutation.validation_status,
          mutation.tumor_alt_count,
          mutation.tumor_ref_count,
          mutation.normal_alt_count,
          mutation.normal_ref_count,
          mutation.amino_acid_change,
          mutation_event.chr,
          mutation_event.start_position,
          mutation_event.end_position,
          mutation_event.reference_allele,
          mutation_event.tumor_seq_allele,
          mutation_event.protein_change,
          mutation_event.mutation_type,
          mutation_event.ncbi_build,
          mutation_event.variant_type,
          mutation_event.refseq_mrna_id,
          mutation_event.protein_pos_start,
          mutation_event.protein_pos_end,
          mutation_event.keyword,
          mutation.annotation_json,
          alteration_driver_annotation.driver_filter,
          alteration_driver_annotation.driver_filter_annotation,
          alteration_driver_annotation.driver_tiers_filter,
          alteration_driver_annotation.driver_tiers_filter_annotation
      """;

  private static final String SELECT_SUMMARY_SQL =
      SELECT_SUMMARY_COLUMNS
          + FROM_BASE_SQL
          + " INNER JOIN mutation_event ON mutation.mutation_event_id = mutation_event.mutation_event_id";

  private static final String SELECT_DETAILED_SQL =
      SELECT_SUMMARY_COLUMNS
          + """
          ,
          gene.entrez_gene_id,
          gene.hugo_gene_symbol,
          gene.type,
          allele_specific_copy_number.ascn_integer_copy_number,
          nullIf(allele_specific_copy_number.ascn_method, ''),
          allele_specific_copy_number.ccf_expected_copies_upper,
          allele_specific_copy_number.ccf_expected_copies,
          allele_specific_copy_number.clonal,
          allele_specific_copy_number.minor_copy_number,
          allele_specific_copy_number.expected_alt_copies,
          allele_specific_copy_number.total_copy_number
          """
          + FROM_BASE_SQL
          + """
           INNER JOIN mutation_event ON mutation.mutation_event_id = mutation_event.mutation_event_id
           INNER JOIN gene ON mutation.entrez_gene_id = gene.entrez_gene_id
           LEFT JOIN allele_specific_copy_number
               ON mutation.mutation_event_id = allele_specific_copy_number.mutation_event_id
              AND mutation.genetic_profile_id = allele_specific_copy_number.genetic_profile_id
              AND mutation.sample_id = allele_specific_copy_number.sample_id
          """;

  private final JdbcClient jdbcClient;

  public JdbcMutationRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public List<Mutation> getMutationsInMultipleMolecularProfiles(
      List<String> molecularProfileIds,
      List<String> sampleIds,
      List<Integer> entrezGeneIds,
      MutationQueryOptions options) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return List.of();
    }
    MutationQueryOptions opts =
        options != null ? options : MutationQueryOptions.defaults(ProjectionType.SUMMARY);
    ProjectionType proj = opts.projection() != null ? opts.projection() : ProjectionType.SUMMARY;

    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildMutationQuerySql(molecularProfileIds, sampleIds, entrezGeneIds, opts, proj, params);

    if (proj == ProjectionType.ID) {
      return jdbcClient.sql(sql).params(params).query(ID_ROW_MAPPER).list();
    }
    StringDeduplicator deduplicator = new StringDeduplicator(256);
    boolean detailed = proj == ProjectionType.DETAILED;
    return jdbcClient
        .sql(sql)
        .params(params)
        .query((rs, rowNum) -> mapSummaryOrDetailedRow(rs, detailed, deduplicator))
        .list();
  }

  @Override
  public Stream<Mutation> streamMutationsInMultipleMolecularProfiles(
      List<String> molecularProfileIds,
      List<String> sampleIds,
      List<Integer> entrezGeneIds,
      MutationQueryOptions options) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return Stream.empty();
    }
    MutationQueryOptions opts =
        options != null ? options : MutationQueryOptions.defaults(ProjectionType.SUMMARY);
    ProjectionType proj = opts.projection() != null ? opts.projection() : ProjectionType.SUMMARY;

    Map<String, Object> params = new LinkedHashMap<>();
    String sql =
        buildMutationQuerySql(molecularProfileIds, sampleIds, entrezGeneIds, opts, proj, params);

    RowMapper<Mutation> mapper =
        switch (proj) {
          case ID -> ID_ROW_MAPPER;
          case DETAILED -> STREAMING_DETAILED_ROW_MAPPER;
          case SUMMARY, META -> STREAMING_SUMMARY_ROW_MAPPER;
        };
    return jdbcClient.sql(sql).params(params).query(mapper).stream();
  }

  @Override
  public MutationMeta getMetaMutationsInMultipleMolecularProfiles(
      List<String> molecularProfileIds, List<String> sampleIds, List<Integer> entrezGeneIds) {
    if (molecularProfileIds == null || molecularProfileIds.isEmpty()) {
      return new MutationMeta(0L, 0L);
    }
    StringBuilder sql =
        new StringBuilder(
                """
                SELECT
                    COUNT(*),
                    COUNT(DISTINCT mutation.sample_id)
                """)
            .append(FROM_BASE_SQL)
            .append(
                " INNER JOIN mutation_event ON mutation.mutation_event_id = mutation_event.mutation_event_id");

    Map<String, Object> params = new LinkedHashMap<>();
    appendWhereClause(sql, params, molecularProfileIds, sampleIds, entrezGeneIds, false);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(META_ROW_MAPPER).single();
  }

  private static String buildMutationQuerySql(
      List<String> molecularProfileIds,
      List<String> sampleIds,
      List<Integer> entrezGeneIds,
      MutationQueryOptions opts,
      ProjectionType proj,
      Map<String, Object> params) {
    String selectBase =
        switch (proj) {
          case ID -> SELECT_ID_SQL;
          case DETAILED -> SELECT_DETAILED_SQL;
          case SUMMARY, META -> SELECT_SUMMARY_SQL;
        };
    StringBuilder sql = new StringBuilder(selectBase);
    appendWhereClause(sql, params, molecularProfileIds, sampleIds, entrezGeneIds, opts.snpOnly());

    String safeSortCol =
        proj != ProjectionType.ID ? MutationSortField.resolveSqlColumn(opts.sortBy()) : null;
    if (safeSortCol != null) {
      String safeDir = "DESC".equalsIgnoreCase(opts.direction()) ? "DESC" : "ASC";
      sql.append(" ORDER BY ").append(safeSortCol).append(' ').append(safeDir);
    } else {
      sql.append(
          " ORDER BY genetic_profile.stable_id ASC, sample.stable_id ASC, mutation.entrez_gene_id ASC");
    }

    if (opts.pageSize() > 0) {
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", opts.pageSize());
      params.put("offset", opts.offset());
    }
    return sql.toString();
  }

  private static void appendWhereClause(
      StringBuilder sql,
      Map<String, Object> params,
      List<String> molecularProfileIds,
      List<String> sampleIds,
      List<Integer> entrezGeneIds,
      boolean snpOnly) {
    List<String> predicates = new ArrayList<>(4);
    Set<String> distinctProfiles = new LinkedHashSet<>(molecularProfileIds);

    if (sampleIds != null && !sampleIds.isEmpty()) {
      Set<String> distinctSamples = new LinkedHashSet<>(sampleIds);
      params.put("sampleIds", distinctSamples);
      if (distinctProfiles.size() == 1) {
        params.put("singleProfileId", distinctProfiles.iterator().next());
        predicates.add("genetic_profile.stable_id = :singleProfileId");
        predicates.add("sample.stable_id IN (:sampleIds)");
      } else {
        params.put("molecularProfileIds", distinctProfiles);
        predicates.add("sample.stable_id IN (:sampleIds)");
        predicates.add("genetic_profile.stable_id IN (:molecularProfileIds)");
      }
    } else {
      params.put("molecularProfileIds", distinctProfiles);
      predicates.add("genetic_profile.stable_id IN (:molecularProfileIds)");
    }

    if (entrezGeneIds != null && !entrezGeneIds.isEmpty()) {
      params.put("entrezGeneIds", entrezGeneIds);
      predicates.add("mutation.entrez_gene_id IN (:entrezGeneIds)");
    }

    if (snpOnly) {
      predicates.add("mutation_event.reference_allele IN ('A', 'T', 'C', 'G')");
      predicates.add("mutation_event.tumor_seq_allele IN ('A', 'T', 'C', 'G')");
    }

    sql.append(" WHERE ").append(String.join(" AND ", predicates));
  }

  private static Mutation mapSummaryOrDetailedRow(
      java.sql.ResultSet rs, boolean detailed, StringDeduplicator deduplicator)
      throws java.sql.SQLException {
    String rawProfileId = rs.getString(1); // 1: genetic_profile.stable_id
    String molecularProfileId =
        deduplicator != null ? deduplicator.intern(rawProfileId) : rawProfileId;
    String sampleId = rs.getString(2); // 2: sample.stable_id
    String patientId = rs.getString(3); // 3: patient.stable_id
    int entrezGeneId = rs.getInt(4); // 4: mutation.entrez_gene_id
    String rawStudyId = rs.getString(5); // 5: cancer_study.cancer_study_identifier
    String studyId = deduplicator != null ? deduplicator.intern(rawStudyId) : rawStudyId;

    String center = rs.getString(6); // 6: mutation.center
    String mutationStatus = rs.getString(7); // 7: mutation.mutation_status
    String validationStatus = rs.getString(8); // 8: mutation.validation_status
    int tumorAltCount = rs.getInt(9); // 9: mutation.tumor_alt_count
    int tumorRefCount = rs.getInt(10); // 10: mutation.tumor_ref_count
    int normalAltCount = rs.getInt(11); // 11: mutation.normal_alt_count
    int normalRefCount = rs.getInt(12); // 12: mutation.normal_ref_count
    String aminoAcidChange = rs.getString(13); // 13: mutation.amino_acid_change
    String rawChr = rs.getString(14); // 14: mutation_event.chr
    String chr = deduplicator != null ? deduplicator.intern(rawChr) : rawChr;
    long startPosition = rs.getLong(15); // 15: mutation_event.start_position
    long endPosition = rs.getLong(16); // 16: mutation_event.end_position
    String referenceAllele = rs.getString(17); // 17: mutation_event.reference_allele
    String tumorSeqAllele = rs.getString(18); // 18: mutation_event.tumor_seq_allele
    String proteinChange = rs.getString(19); // 19: mutation_event.protein_change
    String rawMutType = rs.getString(20); // 20: mutation_event.mutation_type
    String mutationType = deduplicator != null ? deduplicator.intern(rawMutType) : rawMutType;
    String rawNcbi = rs.getString(21); // 21: mutation_event.ncbi_build
    String ncbiBuild = deduplicator != null ? deduplicator.intern(rawNcbi) : rawNcbi;
    String rawVarType = rs.getString(22); // 22: mutation_event.variant_type
    String variantType = deduplicator != null ? deduplicator.intern(rawVarType) : rawVarType;
    String refseqMrnaId = rs.getString(23); // 23: mutation_event.refseq_mrna_id
    int proteinPosStart = rs.getInt(24); // 24: mutation_event.protein_pos_start
    int proteinPosEnd = rs.getInt(25); // 25: mutation_event.protein_pos_end
    String keyword = rs.getString(26); // 26: mutation_event.keyword
    String annotationJson = rs.getString(27); // 27: mutation.annotation_json
    String driverFilter = rs.getString(28); // 28: alteration_driver_annotation.driver_filter
    String driverFilterAnn =
        rs.getString(29); // 29: alteration_driver_annotation.driver_filter_annotation
    String driverTiersFilter =
        rs.getString(30); // 30: alteration_driver_annotation.driver_tiers_filter
    String driverTiersFilterAnn =
        rs.getString(31); // 31: alteration_driver_annotation.driver_tiers_filter_annotation

    Gene gene = null;
    AlleleSpecificCopyNumber ascn = null;
    if (detailed) {
      int geneEntrezId = rs.getInt(32); // 32: gene.entrez_gene_id
      String hugoSymbol = rs.getString(33); // 33: gene.hugo_gene_symbol
      String geneType = rs.getString(34); // 34: gene.type
      gene =
          new Gene(
              geneEntrezId,
              deduplicator != null ? deduplicator.intern(hugoSymbol) : hugoSymbol,
              deduplicator != null ? deduplicator.intern(geneType) : geneType);

      String ascnInt = rs.getString(35); // 35: ascn_integer_copy_number
      String ascnMethod = rs.getString(36); // 36: ascn_method
      double rawUpper = rs.getDouble(37); // 37: ccf_expected_copies_upper
      Double ccfUpper = rs.wasNull() ? null : rawUpper;
      double rawCcf = rs.getDouble(38); // 38: ccf_expected_copies
      Double ccfExpected = rs.wasNull() ? null : rawCcf;
      String clonal = rs.getString(39); // 39: clonal
      int rawMinor = rs.getInt(40); // 40: minor_copy_number
      Integer minorCn = rs.wasNull() ? null : rawMinor;
      int rawExpAlt = rs.getInt(41); // 41: expected_alt_copies
      Integer expAltCn = rs.wasNull() ? null : rawExpAlt;
      int rawTotal = rs.getInt(42); // 42: total_copy_number
      Integer totalCn = rs.wasNull() ? null : rawTotal;

      if (ascnInt != null
          || ascnMethod != null
          || ccfUpper != null
          || ccfExpected != null
          || clonal != null
          || minorCn != null
          || expAltCn != null
          || totalCn != null) {
        ascn =
            new AlleleSpecificCopyNumber(
                ascnInt,
                ascnMethod,
                ccfUpper,
                ccfExpected,
                clonal,
                minorCn,
                expAltCn,
                totalCn);
      }
    }

    return new Mutation(
        molecularProfileId,
        sampleId,
        patientId,
        entrezGeneId,
        studyId,
        StudyTokenUtils.calculateBase64(sampleId, studyId),
        StudyTokenUtils.calculateBase64(patientId, studyId),
        center,
        mutationStatus,
        validationStatus,
        tumorAltCount,
        tumorRefCount,
        normalAltCount,
        normalRefCount,
        aminoAcidChange,
        chr,
        startPosition,
        endPosition,
        referenceAllele,
        tumorSeqAllele,
        proteinChange,
        mutationType,
        ncbiBuild,
        variantType,
        refseqMrnaId,
        proteinPosStart,
        proteinPosEnd,
        keyword,
        annotationJson,
        driverFilter,
        driverFilterAnn,
        driverTiersFilter,
        driverTiersFilterAnn,
        gene,
        ascn);
  }
}