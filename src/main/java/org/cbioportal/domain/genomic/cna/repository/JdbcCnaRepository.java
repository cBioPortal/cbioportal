package org.cbioportal.domain.genomic.cna.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.genomic.cna.CopyNumberSegment;
import org.cbioportal.domain.genomic.cna.DiscreteCnaValue;
import org.cbioportal.domain.genomic.cna.GisticPeak;
import org.cbioportal.domain.genomic.cna.GisticToGene;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCnaRepository implements CnaRepository {

  private static final RowMapper<DiscreteCnaValue> SUMMARY_CNA_ROW_MAPPER =
      (rs, rowNum) ->
          DiscreteCnaValue.of(
              rs.getInt(1), // 1: cna_event.entrez_gene_id
              rs.getInt(2), // 2: cna_event.alteration
              rs.getString(3), // 3: genetic_profile.stable_id
              rs.getString(4), // 4: sample_cna_event.annotation_json
              rs.getString(5), // 5: sample.stable_id
              rs.getString(6), // 6: patient.stable_id
              rs.getString(7), // 7: cancer_study.cancer_study_identifier
              rs.getString(8), // 8: driver_filter
              rs.getString(9), // 9: driver_filter_annotation
              rs.getString(10), // 10: driver_tiers_filter
              rs.getString(11), // 11: driver_tiers_filter_annotation
              null);

  private static final RowMapper<DiscreteCnaValue> DETAILED_CNA_ROW_MAPPER =
      (rs, rowNum) -> {
        int entrezId = rs.getInt(1); // 1: cna_event.entrez_gene_id
        Gene gene =
            new Gene(
                entrezId,
                rs.getString(12), // 12: gene.hugo_gene_symbol
                rs.getString(13) // 13: gene.type
                );
        return DiscreteCnaValue.of(
            entrezId,
            rs.getInt(2), // 2: cna_event.alteration
            rs.getString(3), // 3: genetic_profile.stable_id
            rs.getString(4), // 4: sample_cna_event.annotation_json
            rs.getString(5), // 5: sample.stable_id
            rs.getString(6), // 6: patient.stable_id
            rs.getString(7), // 7: cancer_study.cancer_study_identifier
            rs.getString(8), // 8: driver_filter
            rs.getString(9), // 9: driver_filter_annotation
            rs.getString(10), // 10: driver_tiers_filter
            rs.getString(11), // 11: driver_tiers_filter_annotation
            gene);
      };

  private static final RowMapper<CopyNumberSegment> SEGMENT_ROW_MAPPER =
      (rs, rowNum) ->
          CopyNumberSegment.of(
              rs.getString(1), // 1: copy_number_seg.seg_id
              rs.getInt(2), // 2: copy_number_seg.cancer_study_id
              rs.getString(3), // 3: cancer_study.cancer_study_identifier
              rs.getInt(4), // 4: copy_number_seg.sample_id
              rs.getString(5), // 5: patient.stable_id
              rs.getString(6), // 6: sample.stable_id
              rs.getString(7), // 7: copy_number_seg.chr
              rs.getLong(8), // 8: copy_number_seg.start
              rs.getLong(9), // 9: copy_number_seg.end
              rs.getInt(10), // 10: copy_number_seg.num_probes
              rs.getDouble(11) // 11: copy_number_seg.segment_mean
              );

  private static final RowMapper<GisticPeak> GISTIC_PEAK_ROW_MAPPER =
      (rs, rowNum) ->
          new GisticPeak(
              rs.getInt(1), // 1: gistic.gistic_roi_id
              rs.getString(2), // 2: cancer_study.cancer_study_identifier
              rs.getInt(3), // 3: gistic.chromosome
              rs.getString(4), // 4: gistic.cytoband
              rs.getLong(5), // 5: gistic.wide_peak_start
              rs.getLong(6), // 6: gistic.wide_peak_end
              rs.getDouble(7), // 7: gistic.q_value
              rs.getBoolean(8), // 8: gistic.amp
              List.of());

  private static final RowMapper<GisticToGene> GISTIC_TO_GENE_ROW_MAPPER =
      (rs, rowNum) ->
          new GisticToGene(
              rs.getInt(1), // 1: gistic_to_gene.gistic_roi_id
              rs.getInt(2), // 2: gistic_to_gene.entrez_gene_id
              rs.getString(3) // 3: gene.hugo_gene_symbol
              );

  private static final RowMapper<CountMeta> COUNT_META_ROW_MAPPER =
      (rs, rowNum) -> new CountMeta(rs.getLong(1));

  private static final String DISCRETE_CNA_FROM_SQL =
      """
      FROM sample_cna_event
      INNER JOIN cna_event ON cna_event.cna_event_id = sample_cna_event.cna_event_id
      INNER JOIN genetic_profile ON sample_cna_event.genetic_profile_id = genetic_profile.genetic_profile_id
      INNER JOIN sample ON sample_cna_event.sample_id = sample.internal_id
      INNER JOIN patient ON sample.patient_id = patient.internal_id
      INNER JOIN cancer_study ON patient.cancer_study_id = cancer_study.cancer_study_id
      LEFT JOIN alteration_driver_annotation
          ON sample_cna_event.genetic_profile_id = alteration_driver_annotation.genetic_profile_id
         AND sample_cna_event.sample_id = alteration_driver_annotation.sample_id
         AND sample_cna_event.cna_event_id = alteration_driver_annotation.alteration_event_id
      """;

  private static final String DISCRETE_CNA_SELECT_COLUMNS =
      """
      SELECT
          cna_event.entrez_gene_id,
          cna_event.alteration,
          genetic_profile.stable_id,
          sample_cna_event.annotation_json,
          sample.stable_id,
          patient.stable_id,
          cancer_study.cancer_study_identifier,
          alteration_driver_annotation.driver_filter,
          alteration_driver_annotation.driver_filter_annotation,
          alteration_driver_annotation.driver_tiers_filter,
          alteration_driver_annotation.driver_tiers_filter_annotation
      """;

  private final JdbcClient jdbcClient;

  public JdbcCnaRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Stream<DiscreteCnaValue> streamDiscreteCopyNumbersBySampleListId(
      String molecularProfileId,
      String sampleListId,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes,
      ProjectionType projection) {
    boolean detailed = projection == ProjectionType.DETAILED;
    StringBuilder sql =
        new StringBuilder(DISCRETE_CNA_SELECT_COLUMNS)
            .append(detailed ? ", gene.hugo_gene_symbol, gene.type " : " ")
            .append(DISCRETE_CNA_FROM_SQL)
            .append(
                detailed
                    ? " INNER JOIN gene ON cna_event.entrez_gene_id = gene.entrez_gene_id "
                    : " ");

    Map<String, Object> params = new LinkedHashMap<>();
    appendDiscreteCnaWhere(
        sql, params, molecularProfileId, sampleListId, null, entrezGeneIds, alterationTypes);
    sql.append(
        " ORDER BY cna_event.entrez_gene_id ASC, cna_event.alteration ASC, sample.stable_id ASC");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(detailed ? DETAILED_CNA_ROW_MAPPER : SUMMARY_CNA_ROW_MAPPER)
        .stream();
  }

  @Override
  public Stream<DiscreteCnaValue> streamDiscreteCopyNumbersBySampleIds(
      String molecularProfileId,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes,
      ProjectionType projection) {
    boolean detailed = projection == ProjectionType.DETAILED;
    StringBuilder sql =
        new StringBuilder(DISCRETE_CNA_SELECT_COLUMNS)
            .append(detailed ? ", gene.hugo_gene_symbol, gene.type " : " ")
            .append(DISCRETE_CNA_FROM_SQL)
            .append(
                detailed
                    ? " INNER JOIN gene ON cna_event.entrez_gene_id = gene.entrez_gene_id "
                    : " ");

    Map<String, Object> params = new LinkedHashMap<>();
    appendDiscreteCnaWhere(
        sql, params, molecularProfileId, null, sampleIds, entrezGeneIds, alterationTypes);
    sql.append(
        " ORDER BY cna_event.entrez_gene_id ASC, cna_event.alteration ASC, sample.stable_id ASC");

    return jdbcClient
        .sql(sql.toString())
        .params(params)
        .query(detailed ? DETAILED_CNA_ROW_MAPPER : SUMMARY_CNA_ROW_MAPPER)
        .stream();
  }

  @Override
  public CountMeta getMetaDiscreteCopyNumbersBySampleListId(
      String molecularProfileId,
      String sampleListId,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes) {
    StringBuilder sql = new StringBuilder("SELECT COUNT(*) ").append(DISCRETE_CNA_FROM_SQL);
    Map<String, Object> params = new LinkedHashMap<>();
    appendDiscreteCnaWhere(
        sql, params, molecularProfileId, sampleListId, null, entrezGeneIds, alterationTypes);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public CountMeta getMetaDiscreteCopyNumbersBySampleIds(
      String molecularProfileId,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes) {
    StringBuilder sql = new StringBuilder("SELECT COUNT(*) ").append(DISCRETE_CNA_FROM_SQL);
    Map<String, Object> params = new LinkedHashMap<>();
    appendDiscreteCnaWhere(
        sql, params, molecularProfileId, null, sampleIds, entrezGeneIds, alterationTypes);
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public Stream<CopyNumberSegment> streamCopyNumberSegments(
      Collection<SampleIdentifier> sampleIdentifiers,
      String chromosome,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    if (sampleIdentifiers == null || sampleIdentifiers.isEmpty()) {
      return Stream.empty();
    }
    List<String> colonKeys =
        sampleIdentifiers.stream().map(SampleIdentifier::toColonCompositeKey).distinct().toList();
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                copy_number_seg.seg_id,
                copy_number_seg.cancer_study_id,
                cancer_study.cancer_study_identifier,
                copy_number_seg.sample_id,
                patient.stable_id,
                sample.stable_id,
                copy_number_seg.chr,
                copy_number_seg.start,
                copy_number_seg.end,
                copy_number_seg.num_probes,
                copy_number_seg.segment_mean
            FROM copy_number_seg
            INNER JOIN cancer_study ON copy_number_seg.cancer_study_id = cancer_study.cancer_study_id
            INNER JOIN sample ON copy_number_seg.sample_id = sample.internal_id
            INNER JOIN patient ON sample.patient_id = patient.internal_id
            WHERE concat(cancer_study.cancer_study_identifier, ':', sample.stable_id) IN (:colonKeys)
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("colonKeys", colonKeys);

    if (chromosome != null && !chromosome.isBlank()) {
      params.put("chromosome", chromosome);
      sql.append(" AND copy_number_seg.chr = :chromosome");
    }

    sql.append(" ORDER BY copy_number_seg.seg_id ASC");
    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }

    return jdbcClient.sql(sql.toString()).params(params).query(SEGMENT_ROW_MAPPER).stream();
  }

  @Override
  public CountMeta getMetaCopyNumberSegments(
      Collection<SampleIdentifier> sampleIdentifiers, String chromosome) {
    if (sampleIdentifiers == null || sampleIdentifiers.isEmpty()) {
      return new CountMeta(0L);
    }
    List<String> colonKeys =
        sampleIdentifiers.stream().map(SampleIdentifier::toColonCompositeKey).distinct().toList();
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT COUNT(*)
            FROM copy_number_seg
            INNER JOIN cancer_study ON copy_number_seg.cancer_study_id = cancer_study.cancer_study_id
            INNER JOIN sample ON copy_number_seg.sample_id = sample.internal_id
            INNER JOIN patient ON sample.patient_id = patient.internal_id
            WHERE concat(cancer_study.cancer_study_identifier, ':', sample.stable_id) IN (:colonKeys)
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("colonKeys", colonKeys);
    if (chromosome != null && !chromosome.isBlank()) {
      params.put("chromosome", chromosome);
      sql.append(" AND copy_number_seg.chr = :chromosome");
    }
    sql.append(" SETTINGS use_query_cache = 1");

    return jdbcClient.sql(sql.toString()).params(params).query(COUNT_META_ROW_MAPPER).single();
  }

  @Override
  public List<GisticPeak> getSignificantCopyNumberRegions(
      String studyId,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT
                gistic.gistic_roi_id,
                cancer_study.cancer_study_identifier,
                gistic.chromosome,
                gistic.cytoband,
                gistic.wide_peak_start,
                gistic.wide_peak_end,
                gistic.q_value,
                gistic.amp
            FROM gistic
            INNER JOIN cancer_study ON gistic.cancer_study_id = cancer_study.cancer_study_id
            WHERE cancer_study.cancer_study_identifier = :studyId
            ORDER BY gistic.gistic_roi_id ASC
            """);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("studyId", studyId);

    if (pageSize > 0) {
      int offset = Math.max(0, pageNumber) * pageSize;
      sql.append(" LIMIT :limit OFFSET :offset");
      params.put("limit", pageSize);
      params.put("offset", offset);
    }
    sql.append(" SETTINGS use_query_cache = 1");

    List<GisticPeak> peaks =
        jdbcClient.sql(sql.toString()).params(params).query(GISTIC_PEAK_ROW_MAPPER).list();
    if (peaks.isEmpty() || projection == ProjectionType.ID) {
      return peaks;
    }

    List<Integer> roiIds = peaks.stream().map(GisticPeak::gisticRoiId).toList();
    String genesSql =
        """
        SELECT
            gistic_to_gene.gistic_roi_id,
            gistic_to_gene.entrez_gene_id,
            gene.hugo_gene_symbol
        FROM gistic_to_gene
        INNER JOIN gene ON gistic_to_gene.entrez_gene_id = gene.entrez_gene_id
        WHERE gistic_to_gene.gistic_roi_id IN (:roiIds)
        ORDER BY gene.hugo_gene_symbol ASC
        SETTINGS use_query_cache = 1
        """;
    List<GisticToGene> mappings =
        jdbcClient.sql(genesSql).param("roiIds", roiIds).query(GISTIC_TO_GENE_ROW_MAPPER).list();

    Map<Integer, List<Gene>> genesByRoiId = new LinkedHashMap<>();
    for (GisticToGene m : mappings) {
      genesByRoiId
          .computeIfAbsent(m.gisticRoiId(), k -> new ArrayList<>())
          .add(Gene.idOnly(m.entrezGeneId(), m.hugoGeneSymbol()));
    }

    return peaks.stream()
        .map(p -> p.withGenes(genesByRoiId.getOrDefault(p.gisticRoiId(), List.of())))
        .toList();
  }

  @Override
  public CountMeta getMetaSignificantCopyNumberRegions(String studyId) {
    String sql =
        """
        SELECT COUNT(*)
        FROM gistic
        INNER JOIN cancer_study ON gistic.cancer_study_id = cancer_study.cancer_study_id
        WHERE cancer_study.cancer_study_identifier = :studyId
        SETTINGS use_query_cache = 1
        """;
    return jdbcClient.sql(sql).param("studyId", studyId).query(COUNT_META_ROW_MAPPER).single();
  }

  private static void appendDiscreteCnaWhere(
      StringBuilder sql,
      Map<String, Object> params,
      String molecularProfileId,
      String sampleListId,
      Collection<String> sampleIds,
      Collection<Integer> entrezGeneIds,
      Collection<Integer> alterationTypes) {
    params.put("molecularProfileId", molecularProfileId);
    sql.append(
        """
         WHERE sample_cna_event.genetic_profile_id = (
             SELECT genetic_profile_id FROM genetic_profile WHERE stable_id = :molecularProfileId
         )
        """);

    if (sampleListId != null && !sampleListId.isBlank()) {
      params.put("sampleListId", sampleListId);
      sql.append(
          """
           AND sample_cna_event.sample_id IN (
               SELECT sample_list_list.sample_id
               FROM sample_list_list
               INNER JOIN sample_list ON sample_list_list.list_id = sample_list.list_id
               WHERE sample_list.stable_id = :sampleListId
           )
          """);
    } else if (sampleIds != null && !sampleIds.isEmpty()) {
      params.put("sampleIds", sampleIds);
      sql.append(" AND sample.stable_id IN (:sampleIds)");
    }

    if (entrezGeneIds != null && !entrezGeneIds.isEmpty()) {
      params.put("entrezGeneIds", entrezGeneIds);
      sql.append(" AND cna_event.entrez_gene_id IN (:entrezGeneIds)");
    }

    if (alterationTypes != null && !alterationTypes.isEmpty()) {
      params.put("alterationTypes", alterationTypes);
      sql.append(" AND cna_event.alteration IN (:alterationTypes)");
    }
  }
}
