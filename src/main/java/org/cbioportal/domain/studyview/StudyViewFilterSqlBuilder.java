package org.cbioportal.domain.studyview;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.treatment.TemporalRelation;

public final class StudyViewFilterSqlBuilder {

  private static final String LT = String.valueOf((char) 60);
  private static final String GT = String.valueOf((char) 62);
  private static final String LTE = LT + "=";
  private static final String GTE = GT + "=";

  private StudyViewFilterSqlBuilder() {}

  public static String applyUsingSampleId(
      String sampleUniqueIdColumn, StudyViewFilterContext ctx, Map<String, Object> params) {
    return sampleUniqueIdColumn + " IN (" + buildSampleUniqueIdsSubquery(ctx, params) + ")";
  }

  public static String applyUsingPatientId(
      String patientUniqueIdColumn, StudyViewFilterContext ctx, Map<String, Object> params) {
    return patientUniqueIdColumn
        + " IN (SELECT patient_unique_id FROM sample_derived WHERE sample_unique_id IN ("
        + buildSampleUniqueIdsSubquery(ctx, params)
        + "))";
  }

  public static String buildSampleUniqueIdsSubquery(
      StudyViewFilterContext ctx, Map<String, Object> params) {
    List<String> intersectBlocks = new ArrayList<>();
    List<String> studyIds = ctx.effectiveStudyIds();

    // 1. Study IDs filter
    if (!studyIds.isEmpty()) {
      params.put("svf_studyIds", studyIds);
      intersectBlocks.add(
          "SELECT sample_unique_id FROM sample_derived WHERE cancer_study_identifier IN (:svf_studyIds)");
    }

    // 2. Case lists (outer INTERSECT, inner OR)
    if (ctx.caseLists() != null && !ctx.caseLists().isEmpty()) {
      List<String> groupQueries = new ArrayList<>(ctx.caseLists().size());
      for (int i = 0; i < ctx.caseLists().size(); i++) {
        List<String> listGroup = ctx.caseLists().get(i);
        if (listGroup == null || listGroup.isEmpty()) {
          continue;
        }
        List<String> orPredicates = new ArrayList<>(listGroup.size());
        for (int j = 0; j < listGroup.size(); j++) {
          String pName = "svf_caseList_" + i + "_" + j;
          params.put(pName, listGroup.get(j));
          orPredicates.add("sl.stable_id LIKE concat('%_', :" + pName + ")");
        }
        groupQueries.add(
            "SELECT sample_unique_id FROM sample_list_list AS sll "
                + "LEFT JOIN sample_derived AS s ON sll.sample_id = s.internal_id "
                + "LEFT JOIN sample_list AS sl ON sll.list_id = sl.list_id "
                + "WHERE ("
                + String.join(" OR ", orPredicates)
                + ")");
      }
      if (!groupQueries.isEmpty()) {
        intersectBlocks.add("SELECT * FROM (" + String.join(" INTERSECT ", groupQueries) + ")");
      }
    }

    // 3. Genomic profiles (outer INTERSECT)
    if (ctx.genomicProfiles() != null && !ctx.genomicProfiles().isEmpty()) {
      List<String> andGroups = new ArrayList<>(ctx.genomicProfiles().size());
      for (int i = 0; i < ctx.genomicProfiles().size(); i++) {
        List<String> group = ctx.genomicProfiles().get(i);
        if (group == null || group.isEmpty()) {
          continue;
        }
        StringBuilder q =
            new StringBuilder(
                """
                SELECT sample_derived.sample_unique_id
                FROM sample_profile
                INNER JOIN genetic_profile AS gp ON sample_profile.genetic_profile_id = gp.genetic_profile_id
                INNER JOIN cancer_study AS cs ON gp.cancer_study_id = cs.cancer_study_id
                INNER JOIN sample_derived ON sample_profile.sample_id = sample_derived.internal_id
                """);
        if (!studyIds.isEmpty()) {
          List<String> profileIds = new ArrayList<>(studyIds.size() * group.size());
          for (String sId : studyIds) {
            for (String gpId : group) {
              profileIds.add(sId + "_" + gpId);
            }
          }
          String pName = "svf_genomicProfiles_" + i;
          params.put(pName, profileIds);
          q.append(
              " WHERE sample_derived.cancer_study_identifier IN (:svf_studyIds)"
                  + " AND gp.stable_id IN (:"
                  + pName
                  + ")");
        }
        andGroups.add(q.toString());
      }
      if (!andGroups.isEmpty()) {
        intersectBlocks.add("SELECT * FROM (" + String.join(" INTERSECT ", andGroups) + ")");
      }
    }

    // 4. Explicit sampleIdentifiers
    List<String> filteredSamples = ctx.filteredSampleCompositeKeys();
    if (!filteredSamples.isEmpty()) {
      params.put("svf_filteredSampleIds", filteredSamples);
      intersectBlocks.add(
          "SELECT sample_unique_id FROM sample_derived WHERE sample_unique_id IN (:svf_filteredSampleIds)");
    }

    // 5. Custom data filters
    if (ctx.customDataFilters() != null
        && !ctx.customDataFilters().isEmpty()
        && ctx.customSampleIdentifiers() != null) {
      appendCustomDataFilters(intersectBlocks, ctx, params);
    }

    // 6. Gene filters
    if (ctx.geneFilters() != null && !ctx.geneFilters().isEmpty()) {
      appendGeneFilters(intersectBlocks, ctx.geneFilters(), params);
    }

    // 7. Mutation data filters
    if (ctx.mutationDataFilters() != null && !ctx.mutationDataFilters().isEmpty()) {
      appendMutationDataFilters(intersectBlocks, ctx.mutationDataFilters(), studyIds, params);
    }

    // 8. Sample treatment filters
    if (ctx.sampleTreatmentFilters() != null && ctx.sampleTreatmentFilters().hasFilters()) {
      appendSampleTreatmentFilters(intersectBlocks, ctx.sampleTreatmentFilters(), studyIds, params);
    }

    // 9. Genomic data filters
    if (ctx.genomicDataFilters() != null && !ctx.genomicDataFilters().isEmpty()) {
      appendGenomicDataFilters(intersectBlocks, ctx.genomicDataFilters(), studyIds, params);
    }

    // 10. Generic assay data filters
    if (ctx.categorizedGenericAssayDataCountFilter() != null) {
      appendGenericAssayDataFilters(
          intersectBlocks, ctx.categorizedGenericAssayDataCountFilter(), params);
    }

    // 11. Generic assay selection filters
    if (ctx.genericAssaySelectionFilters() != null
        && !ctx.genericAssaySelectionFilters().isEmpty()) {
      appendGenericAssaySelectionFilters(
          intersectBlocks, ctx.genericAssaySelectionFilters(), studyIds, params);
    }

    // 12. Clinical data filters
    if (ctx.clinicalDataFilters() != null && !ctx.clinicalDataFilters().isEmpty()) {
      appendClinicalDataFilters(intersectBlocks, ctx, studyIds, params);
    }

    // 13. Clinical event filters
    if (ctx.clinicalEventFilters() != null && !ctx.clinicalEventFilters().isEmpty()) {
      appendClinicalEventFilters(intersectBlocks, ctx.clinicalEventFilters(), studyIds, params);
    }

    // 14. Patient treatment filters
    if (ctx.patientTreatmentFilters() != null && ctx.patientTreatmentFilters().hasFilters()) {
      appendPatientTreatmentFilters(
          intersectBlocks, ctx.patientTreatmentFilters(), studyIds, params);
    }

    if (intersectBlocks.isEmpty()) {
      return "SELECT sample_unique_id FROM sample_derived WHERE 1 = 0";
    }
    return String.join(" INTERSECT ", intersectBlocks);
  }

  private static void appendCustomDataFilters(
      List<String> intersectBlocks, StudyViewFilterContext ctx, Map<String, Object> params) {
    List<String> passedIds = new ArrayList<>();
    passedIds.add("");
    List<String> allIds = new ArrayList<>();
    allIds.add("");
    for (CustomSampleIdentifier csi : ctx.customSampleIdentifiers()) {
      if (csi != null && csi.uniqueSampleId() != null) {
        allIds.add(csi.uniqueSampleId());
        if (!csi.isFilteredOut()) {
          passedIds.add(csi.uniqueSampleId());
        }
      }
    }
    params.put("svf_customPassedIds", passedIds);
    params.put("svf_customAllIds", allIds);

    List<String> filterClauses = new ArrayList<>(ctx.customDataFilters().size());
    for (ClinicalDataFilter cdf : ctx.customDataFilters()) {
      boolean hasNA = cdf.values() != null && cdf.values().stream().anyMatch(DataFilterValue::isNA);
      if (hasNA) {
        filterClauses.add(
            "(sample_unique_id IN (:svf_customPassedIds) OR sample_unique_id NOT IN (:svf_customAllIds))");
      } else {
        filterClauses.add("(sample_unique_id IN (:svf_customPassedIds))");
      }
    }
    if (!filterClauses.isEmpty()) {
      intersectBlocks.add(
          "SELECT sample_unique_id FROM sample_derived WHERE "
              + String.join(" AND ", filterClauses));
    }
  }

  private static void appendGeneFilters(
      List<String> intersectBlocks, List<GeneFilter> geneFilters, Map<String, Object> params) {
    for (int i = 0; i < geneFilters.size(); i++) {
      GeneFilter gf = geneFilters.get(i);
      if (gf == null
          || gf.molecularProfileIds() == null
          || gf.molecularProfileIds().isEmpty()
          || gf.geneQueries() == null) {
        continue;
      }
      String profParam = "svf_gf_profiles_" + i;
      params.put(profParam, gf.molecularProfileIds());

      for (int j = 0; j < gf.geneQueries().size(); j++) {
        List<GeneFilterQuery> queryList = gf.geneQueries().get(j);
        if (queryList == null || queryList.isEmpty()) {
          continue;
        }
        List<String> orClauses = new ArrayList<>(queryList.size());
        for (int k = 0; k < queryList.size(); k++) {
          GeneFilterQuery q = queryList.get(k);
          String hugoParam = "svf_gf_hugo_" + i + "_" + j + "_" + k;
          params.put(hugoParam, q.hugoGeneSymbol());
          StringBuilder clause = new StringBuilder("hugo_gene_symbol = :").append(hugoParam);
          if (q.alterations() != null && !q.alterations().isEmpty()) {
            List<String> codes = q.alterations().stream().map(CnaAlterationType::code).toList();
            String cnaParam = "svf_gf_cna_" + i + "_" + j + "_" + k;
            params.put(cnaParam, codes);
            clause.append(" AND cna_alteration IN (:").append(cnaParam).append(')');
          }
          orClauses.add("(" + clause + ")");
        }
        intersectBlocks.add(
            "SELECT sample_unique_id FROM genomic_event_derived WHERE genetic_profile_stable_id IN (:"
                + profParam
                + ") AND ("
                + String.join(" OR ", orClauses)
                + ")");
      }
    }
  }

  private static void appendMutationDataFilters(
      List<String> intersectBlocks,
      List<MutationDataFilter> filters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyPredicate =
        studyIds.isEmpty() ? "" : "cancer_study_identifier IN (:svf_studyIds) AND ";

    for (int i = 0; i < filters.size(); i++) {
      MutationDataFilter mf = filters.get(i);
      if (mf == null || mf.values() == null || mf.values().isEmpty()) {
        continue;
      }
      String geneParam = "svf_mut_gene_" + i;
      params.put(geneParam, mf.hugoGeneSymbol());

      if (mf.categorization() == MutationFilterCategorization.MUTATED) {
        List<DataFilterValue> options = mf.values().getFirst();
        List<String> unions = new ArrayList<>(options.size());
        for (DataFilterValue val : options) {
          switch (val.value()) {
            case "MUTATED" -> unions.add("SELECT sample_unique_id FROM mutated_samples");
            case "NOT_MUTATED" ->
                unions.add(
                    "SELECT sample_unique_id FROM profiled_samples WHERE sample_unique_id NOT IN (SELECT sample_unique_id FROM mutated_samples)");
            case "NOT_PROFILED" ->
                unions.add(
                    "SELECT sample_unique_id FROM all_samples WHERE sample_unique_id NOT IN (SELECT sample_unique_id FROM profiled_samples)");
            default -> {}
          }
        }
        if (!unions.isEmpty()) {
          String allSamplesWhere =
              studyIds.isEmpty() ? "" : " WHERE cancer_study_identifier IN (:svf_studyIds)";
          intersectBlocks.add(
              "WITH all_samples AS (SELECT sample_unique_id FROM sample_derived"
                  + allSamplesWhere
                  + "), profiled_samples AS ("
                  + "SELECT DISTINCT sgp.sample_unique_id FROM sample_to_gene_panel_derived AS sgp "
                  + "INNER JOIN gene_panel_to_gene_derived AS gpg ON sgp.gene_panel_id = gpg.gene_panel_id "
                  + "WHERE "
                  + studyPredicate
                  + "gpg.gene = :"
                  + geneParam
                  + " AND sgp.alteration_type = 'MUTATION_EXTENDED'"
                  + "), mutated_samples AS ("
                  + "SELECT DISTINCT sample_unique_id FROM genomic_event_derived WHERE "
                  + studyPredicate
                  + "hugo_gene_symbol = :"
                  + geneParam
                  + " AND variant_type = 'mutation'"
                  + ") SELECT DISTINCT sample_unique_id FROM ("
                  + String.join(" UNION ALL ", unions)
                  + ")");
        }
      } else if (mf.categorization() == MutationFilterCategorization.MUTATION_TYPE) {
        for (int j = 0; j < mf.values().size(); j++) {
          List<DataFilterValue> group = mf.values().get(j);
          if (group == null || group.isEmpty()) {
            continue;
          }
          List<String> mutTypes = group.stream().map(DataFilterValue::value).toList();
          String typeParam = "svf_mut_types_" + i + "_" + j;
          params.put(typeParam, mutTypes);
          intersectBlocks.add(
              "SELECT DISTINCT sample_unique_id FROM genomic_event_derived WHERE hugo_gene_symbol = :"
                  + geneParam
                  + " AND variant_type = 'mutation' AND mutation_type IN (:"
                  + typeParam
                  + ")");
        }
      }
    }
  }

  private static void appendSampleTreatmentFilters(
      List<String> intersectBlocks,
      AndedSampleTreatmentFilters sampleTreatmentFilters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyClause =
        studyIds.isEmpty() ? "" : "cancer_study_identifier IN (:svf_studyIds) AND ";

    List<OredSampleTreatmentFilters> andGroups = sampleTreatmentFilters.filters();
    for (int i = 0; i < andGroups.size(); i++) {
      OredSampleTreatmentFilters orGroup = andGroups.get(i);
      if (orGroup == null || !orGroup.hasFilters()) {
        continue;
      }
      List<String> orPredicates = new ArrayList<>(orGroup.filters().size());
      for (int j = 0; j < orGroup.filters().size(); j++) {
        SampleTreatmentFilter stf = orGroup.filters().get(j);
        String txParam = "svf_stx_" + i + "_" + j;
        params.put(txParam, stf.treatment());
        String comparator = stf.time() == TemporalRelation.Pre ? LTE : GT;
        orPredicates.add(
            "(cedd_inner.treatment = :"
                + txParam
                + " AND cedd.time_taken "
                + comparator
                + " cedd_inner.treatment_time_taken)");
      }
      intersectBlocks.add(
          "SELECT concat(cedd.cancer_study_identifier, '_', cedd.sample_id) AS sample_unique_id "
              + "FROM ("
              + "SELECT cedd.value AS sample_id, cedd.patient_unique_id AS patient_unique_id, "
              + "min(cedd.start_date) AS time_taken, cedd.cancer_study_identifier AS cancer_study_identifier "
              + "FROM clinical_event_data_derived AS cedd WHERE "
              + studyClause
              + "(event_type ILIKE 'Sample Acquisition' OR event_type ILIKE 'SPECIMEN') AND key = 'SAMPLE_ID' "
              + "GROUP BY patient_unique_id, cedd.value, cancer_study_identifier"
              + ") AS cedd INNER JOIN ("
              + "SELECT patient_unique_id, value AS treatment, argMin(start_date, start_date) AS treatment_time_taken "
              + "FROM clinical_event_data_derived WHERE "
              + studyClause
              + "lower(event_type) = 'treatment' AND key = 'AGENT' GROUP BY patient_unique_id, value"
              + ") AS cedd_inner ON cedd_inner.patient_unique_id = cedd.patient_unique_id "
              + "WHERE ("
              + String.join(" OR ", orPredicates)
              + ") GROUP BY patient_unique_id, cedd.sample_id, cedd.time_taken, "
              + "cedd.cancer_study_identifier, cedd_inner.treatment, cedd_inner.treatment_time_taken");
    }
  }

  private static void appendGenomicDataFilters(
      List<String> intersectBlocks,
      List<GenomicDataFilter> filters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyAnd = studyIds.isEmpty() ? "" : " AND cancer_study_identifier IN (:svf_studyIds)";
    String studyWherePrefix =
        studyIds.isEmpty() ? "" : "cancer_study_identifier IN (:svf_studyIds) AND ";

    for (int i = 0; i < filters.size(); i++) {
      GenomicDataFilter gdf = filters.get(i);
      if (gdf == null || !gdf.hasValues()) {
        continue;
      }
      String profParam = "svf_gdf_prof_" + i;
      String geneParam = "svf_gdf_gene_" + i;
      params.put(profParam, gdf.profileType());
      params.put(geneParam, gdf.hugoGeneSymbol());

      if (gdf.isCategoricalCnaOrGistic()) {
        List<String> orPreds = new ArrayList<>(gdf.values().size());
        for (int j = 0; j < gdf.values().size(); j++) {
          DataFilterValue v = gdf.values().get(j);
          if (v.isNA()) {
            orPreds.add("alteration_value IS NULL");
          } else {
            String valParam = "svf_gdf_val_" + i + "_" + j;
            params.put(valParam, v.value());
            orPreds.add("alteration_value = :" + valParam);
          }
        }
        intersectBlocks.add(
            "(WITH cna_query AS ("
                + "SELECT sample_unique_id AS sampleUniqueId, alteration_value "
                + "FROM genetic_alteration_derived WHERE profile_type = :"
                + profParam
                + " AND hugo_gene_symbol = :"
                + geneParam
                + studyAnd
                + ") SELECT DISTINCT sd.sample_unique_id FROM sample_derived AS sd "
                + "LEFT JOIN cna_query ON sd.sample_unique_id = cna_query.sampleUniqueId "
                + "WHERE "
                + studyWherePrefix
                + "("
                + String.join(" OR ", orPreds)
                + "))");
      } else {
        boolean hasNA = gdf.values().stream().anyMatch(DataFilterValue::isNA);
        boolean hasNum = gdf.values().stream().anyMatch(v -> !v.isNA());
        String baseAlterations =
            "SELECT sample_unique_id, alteration_value FROM genetic_alteration_derived "
                + "WHERE profile_type = :"
                + profParam
                + " AND hugo_gene_symbol = :"
                + geneParam
                + studyAnd;
        List<String> parts = new ArrayList<>(2);
        if (hasNA) {
          parts.add(
              "SELECT DISTINCT sd.sample_unique_id FROM sample_derived AS sd "
                  + "LEFT JOIN ("
                  + baseAlterations
                  + ") AS genomic_numerical_query ON sd.sample_unique_id = genomic_numerical_query.sample_unique_id "
                  + "WHERE alteration_value IS NULL");
        }
        if (hasNum) {
          parts.add(
              "SELECT DISTINCT sample_unique_id FROM ("
                  + baseAlterations
                  + ") AS genomic_numerical_query WHERE "
                  + buildNumericalDataFilterSql(
                      "alteration_value", gdf.values(), "svf_gdf_num_" + i, params));
        }
        if (!parts.isEmpty()) {
          intersectBlocks.add("(" + String.join(" UNION ALL ", parts) + ")");
        }
      }
    }
  }

  private static void appendGenericAssayDataFilters(
      List<String> intersectBlocks,
      CategorizedGenericAssayDataCountFilter cat,
      Map<String, Object> params) {
    if (cat.sampleNumericalGenericAssayDataFilters() != null) {
      for (int i = 0; i < cat.sampleNumericalGenericAssayDataFilters().size(); i++) {
        GenericAssayDataFilter f = cat.sampleNumericalGenericAssayDataFilters().get(i);
        intersectBlocks.add(buildNumericalGenericAssaySql(f, "svf_ga_snum_" + i, params));
      }
    }
    if (cat.sampleCategoricalGenericAssayDataFilters() != null) {
      for (int i = 0; i < cat.sampleCategoricalGenericAssayDataFilters().size(); i++) {
        GenericAssayDataFilter f = cat.sampleCategoricalGenericAssayDataFilters().get(i);
        intersectBlocks.add(
            buildCategoricalGenericAssaySql(f, "sample", "svf_ga_scat_" + i, params));
      }
    }
    if (cat.patientCategoricalGenericAssayDataFilters() != null) {
      for (int i = 0; i < cat.patientCategoricalGenericAssayDataFilters().size(); i++) {
        GenericAssayDataFilter f = cat.patientCategoricalGenericAssayDataFilters().get(i);
        intersectBlocks.add(
            buildCategoricalGenericAssaySql(f, "patient", "svf_ga_pcat_" + i, params));
      }
    }
  }

  private static String buildNumericalGenericAssaySql(
      GenericAssayDataFilter f, String prefix, Map<String, Object> params) {
    String profParam = prefix + "_prof";
    String idParam = prefix + "_id";
    params.put(profParam, f.profileType());
    params.put(idParam, f.stableId());
    String selectAll =
        "SELECT sample_unique_id, patient_unique_id, value, datatype FROM generic_assay_data_derived "
            + "WHERE profile_type = :"
            + profParam
            + " AND entity_stable_id = :"
            + idParam;
    boolean hasNA = f.values().stream().anyMatch(DataFilterValue::isNA);
    boolean hasNum = f.values().stream().anyMatch(v -> !v.isNA());
    List<String> parts = new ArrayList<>(2);
    if (hasNA) {
      parts.add(
          "SELECT DISTINCT sd.sample_unique_id FROM sample_derived AS sd LEFT JOIN ("
              + selectAll
              + ") AS generic_numerical_query ON sd.sample_unique_id = generic_numerical_query.sample_unique_id "
              + "WHERE datatype = 'LIMIT-VALUE' AND (value IS NULL OR "
              + normalizeAttributeValueSql("value")
              + " = 'NA')");
    }
    if (hasNum) {
      parts.add(
          "SELECT DISTINCT sample_unique_id FROM ("
              + selectAll
              + ") AS generic_numerical_query WHERE datatype = 'LIMIT-VALUE' AND "
              + normalizeAttributeValueSql("value")
              + " != 'NA' AND "
              + buildNumericalDataFilterSql("value", f.values(), prefix + "_num", params));
    }
    return "(" + String.join(" UNION ALL ", parts) + ")";
  }

  private static String buildCategoricalGenericAssaySql(
      GenericAssayDataFilter f, String type, String prefix, Map<String, Object> params) {
    String profParam = prefix + "_prof";
    String idParam = prefix + "_id";
    params.put(profParam, f.profileType());
    params.put(idParam, f.stableId());
    String joinCondition =
        "sample".equals(type)
            ? "sd.sample_unique_id = generic_assay_query.sample_unique_id"
            : "sd.patient_unique_id = generic_assay_query.patient_unique_id";
    List<String> orPreds = new ArrayList<>(f.values().size());
    for (int i = 0; i < f.values().size(); i++) {
      DataFilterValue v = f.values().get(i);
      if (v.isNA()) {
        orPreds.add("(value IS NULL OR " + normalizeAttributeValueSql("value") + " = 'NA')");
      } else {
        String valParam = prefix + "_val_" + i;
        params.put(valParam, v.value());
        orPreds.add("(value ILIKE :" + valParam + ")");
      }
    }
    return "(SELECT sd.sample_unique_id FROM sample_derived AS sd LEFT JOIN ("
        + "SELECT sample_unique_id, patient_unique_id, value, datatype FROM generic_assay_data_derived "
        + "WHERE profile_type = :"
        + profParam
        + " AND entity_stable_id = :"
        + idParam
        + ") AS generic_assay_query ON "
        + joinCondition
        + " WHERE datatype != 'LIMIT-VALUE' AND ("
        + String.join(" OR ", orPreds)
        + "))";
  }

  private static void appendGenericAssaySelectionFilters(
      List<String> intersectBlocks,
      List<GenericAssaySelectionFilter> filters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyScope =
        studyIds.isEmpty()
            ? ""
            : " AND gad.sample_unique_id IN (SELECT sample_unique_id FROM sample_derived WHERE cancer_study_identifier IN (:svf_studyIds))";

    for (int i = 0; i < filters.size(); i++) {
      GenericAssaySelectionFilter f = filters.get(i);
      if (f == null || !f.hasValues()) {
        continue;
      }
      String profParam = "svf_gas_prof_" + i;
      params.put(profParam, f.profileType());
      List<String> groupQueries = new ArrayList<>(f.values().size());

      for (int j = 0; j < f.values().size(); j++) {
        List<GenericAssaySelectionValue> group = f.values().get(j);
        if (group == null || group.isEmpty()) {
          continue;
        }
        List<String> orPreds = new ArrayList<>(group.size());
        for (int k = 0; k < group.size(); k++) {
          GenericAssaySelectionValue sv = group.get(k);
          String idParam = "svf_gas_id_" + i + "_" + j + "_" + k;
          params.put(idParam, sv.stableId());
          if ("NA".equals(sv.value())) {
            orPreds.add(
                "(gad.entity_stable_id = :"
                    + idParam
                    + " AND (gad.value IS NULL OR "
                    + normalizeAttributeValueSql("gad.value")
                    + " = 'NA'))");
          } else {
            String valParam = "svf_gas_val_" + i + "_" + j + "_" + k;
            params.put(valParam, sv.value());
            orPreds.add(
                "(gad.entity_stable_id = :"
                    + idParam
                    + " AND lower("
                    + normalizeAttributeValueSql("gad.value")
                    + ") = lower(:"
                    + valParam
                    + "))");
          }
        }
        String keyCol = f.patientLevel() ? "patient_unique_id" : "sample_unique_id";
        groupQueries.add(
            "SELECT DISTINCT sd.sample_unique_id FROM sample_derived AS sd WHERE sd."
                + keyCol
                + " IN (SELECT DISTINCT "
                + keyCol
                + " FROM generic_assay_data_derived AS gad WHERE gad.profile_type = :"
                + profParam
                + " AND gad.datatype != 'LIMIT-VALUE'"
                + studyScope
                + " AND ("
                + String.join(" OR ", orPreds)
                + "))");
      }
      if (!groupQueries.isEmpty()) {
        intersectBlocks.add("(" + String.join(" INTERSECT ", groupQueries) + ")");
      }
    }
  }

  private static void appendClinicalDataFilters(
      List<String> intersectBlocks,
      StudyViewFilterContext ctx,
      List<String> studyIds,
      Map<String, Object> params) {
    for (int i = 0; i < ctx.clinicalDataFilters().size(); i++) {
      ClinicalDataFilter cdf = ctx.clinicalDataFilters().get(i);
      if (cdf == null || !cdf.hasValues()) {
        continue;
      }
      boolean isCategorical = ctx.isCategoricalClinicalDataFilter(cdf);
      String prefix = "svf_cdf_" + i;
      String sampleSubquery =
          isCategorical
              ? buildCategoricalClinicalFilterSql(
                  cdf, "sample_unique_id", "sample", studyIds, prefix + "_s", params)
              : buildNumericalClinicalFilterSql(
                  cdf, "sample_unique_id", "sample", studyIds, prefix + "_s", params);
      String patientSubquery =
          isCategorical
              ? buildCategoricalClinicalFilterSql(
                  cdf, "patient_unique_id", "patient", studyIds, prefix + "_p", params)
              : buildNumericalClinicalFilterSql(
                  cdf, "patient_unique_id", "patient", studyIds, prefix + "_p", params);

      intersectBlocks.add(
          "("
              + sampleSubquery
              + " UNION DISTINCT SELECT sample_unique_id FROM sample_derived WHERE patient_unique_id IN ("
              + patientSubquery
              + "))");
    }
  }

  private static String buildCategoricalClinicalFilterSql(
      ClinicalDataFilter cdf,
      String uniqueIdCol,
      String type,
      List<String> studyIds,
      String prefix,
      Map<String, Object> params) {
    String attrParam = prefix + "_attr";
    params.put(attrParam, cdf.attributeId());
    boolean hasNA = cdf.values().stream().anyMatch(DataFilterValue::isNA);
    String studyScope =
        studyIds.isEmpty() ? "" : " AND cs.cancer_study_identifier IN (:svf_studyIds)";
    String cddStudyScope =
        studyIds.isEmpty() ? "" : " AND cancer_study_identifier IN (:svf_studyIds)";
    int patientFlag = "patient".equals(type) ? 1 : 0;

    List<String> orPreds = new ArrayList<>(cdf.values().size());
    for (int i = 0; i < cdf.values().size(); i++) {
      DataFilterValue v = cdf.values().get(i);
      if (v.isNA()) {
        orPreds.add(
            "(empty(categorical_clinical_data.attribute_value) OR "
                + normalizeAttributeValueSql("categorical_clinical_data.attribute_value")
                + " = 'NA')");
      } else {
        String valParam = prefix + "_val_" + i;
        params.put(valParam, v.value());
        orPreds.add("(categorical_clinical_data.attribute_value ILIKE :" + valParam + ")");
      }
    }

    String joinCol = "sample".equals(type) ? "sample_unique_id" : "patient_unique_id";
    StringBuilder sql =
        new StringBuilder()
            .append("(WITH ")
            .append(buildStudyAttributeCtes(attrParam, studyScope))
            .append(
                ", study_attribute_levels AS (SELECT DISTINCT cs.cancer_study_identifier AS cancer_study_identifier "
                    + "FROM clinical_attribute_meta AS cam INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id "
                    + "WHERE cam.attr_id = :")
            .append(attrParam)
            .append(" AND cam.patient_attribute = ")
            .append(patientFlag)
            .append(studyScope)
            .append(") SELECT sd.")
            .append(uniqueIdCol)
            .append(
                " FROM sample_derived AS sd INNER JOIN study_attribute_levels AS sal ON sd.cancer_study_identifier = sal.cancer_study_identifier "
                    + "LEFT JOIN (SELECT sample_unique_id, patient_unique_id, attribute_value FROM clinical_data_derived WHERE attribute_name = :")
            .append(attrParam)
            .append(" AND type = '")
            .append(type)
            .append("'")
            .append(cddStudyScope)
            .append(") AS categorical_clinical_data ON sd.")
            .append(joinCol)
            .append(" = categorical_clinical_data.")
            .append(joinCol)
            .append(" WHERE (")
            .append(String.join(" OR ", orPreds))
            .append(")");

    if (hasNA) {
      sql.append(" UNION ALL SELECT DISTINCT sd.")
          .append(uniqueIdCol)
          .append(
              " FROM sample_derived AS sd INNER JOIN study_without_attribute AS swa ON sd.cancer_study_identifier = swa.cancer_study_identifier");
    }
    sql.append(")");
    return sql.toString();
  }

  private static String buildNumericalClinicalFilterSql(
      ClinicalDataFilter cdf,
      String uniqueIdCol,
      String type,
      List<String> studyIds,
      String prefix,
      Map<String, Object> params) {
    String attrParam = prefix + "_attr";
    params.put(attrParam, cdf.attributeId());
    boolean hasNA = cdf.values().stream().anyMatch(DataFilterValue::isNA);
    boolean hasNum = cdf.values().stream().anyMatch(v -> !v.isNA());
    String studyScope =
        studyIds.isEmpty() ? "" : " AND cs.cancer_study_identifier IN (:svf_studyIds)";
    String cddStudyScope =
        studyIds.isEmpty() ? "" : " AND cancer_study_identifier IN (:svf_studyIds)";
    int patientFlag = "patient".equals(type) ? 1 : 0;
    String joinCol = "sample".equals(type) ? "sample_unique_id" : "patient_unique_id";

    List<String> unionParts = new ArrayList<>(2);
    if (hasNA) {
      unionParts.add(
          "(SELECT DISTINCT sd."
              + uniqueIdCol
              + " FROM sample_derived AS sd INNER JOIN study_attribute_levels AS sal ON sd.cancer_study_identifier = sal.cancer_study_identifier "
              + "LEFT JOIN (SELECT sample_unique_id, patient_unique_id, attribute_value FROM clinical_data_derived WHERE attribute_name = :"
              + attrParam
              + " AND type = '"
              + type
              + "'"
              + cddStudyScope
              + ") AS categorical_clinical_data ON sd."
              + joinCol
              + " = categorical_clinical_data."
              + joinCol
              + " WHERE (empty(categorical_clinical_data.attribute_value) OR "
              + normalizeAttributeValueSql("categorical_clinical_data.attribute_value")
              + " = 'NA') UNION ALL SELECT DISTINCT sd."
              + uniqueIdCol
              + " FROM sample_derived AS sd INNER JOIN study_without_attribute AS swa ON sd.cancer_study_identifier = swa.cancer_study_identifier)");
    }
    if (hasNum) {
      unionParts.add(
          "SELECT cdd."
              + uniqueIdCol
              + " FROM clinical_data_derived AS cdd INNER JOIN study_attribute_levels AS sal ON cdd.cancer_study_identifier = sal.cancer_study_identifier "
              + "WHERE cdd.attribute_name = :"
              + attrParam
              + " AND cdd.type = '"
              + type
              + "' AND "
              + buildNumericalDataFilterSql(
                  "cdd.attribute_value", cdf.values(), prefix + "_num", params));
    }

    return "(WITH "
        + buildStudyAttributeCtes(attrParam, studyScope)
        + ", study_attribute_levels AS (SELECT DISTINCT cs.cancer_study_identifier AS cancer_study_identifier "
        + "FROM clinical_attribute_meta AS cam INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id "
        + "WHERE cam.attr_id = :"
        + attrParam
        + " AND cam.patient_attribute = "
        + patientFlag
        + studyScope
        + ") "
        + String.join(" UNION ALL ", unionParts)
        + ")";
  }

  private static String buildStudyAttributeCtes(String attrParam, String studyScope) {
    return "study_with_attribute AS (SELECT DISTINCT cs.cancer_study_identifier AS cancer_study_identifier "
        + "FROM clinical_attribute_meta AS cam INNER JOIN cancer_study AS cs ON cam.cancer_study_id = cs.cancer_study_id "
        + "WHERE cam.attr_id = :"
        + attrParam
        + studyScope
        + "), study_without_attribute AS (SELECT DISTINCT cs.cancer_study_identifier AS cancer_study_identifier "
        + "FROM cancer_study AS cs WHERE cs.cancer_study_identifier NOT IN (SELECT cancer_study_identifier FROM study_with_attribute)"
        + studyScope
        + ")";
  }

  private static void appendClinicalEventFilters(
      List<String> intersectBlocks,
      List<DataFilter> filters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyScope = studyIds.isEmpty() ? "" : "cancer_study_identifier IN (:svf_studyIds) AND ";
    for (int i = 0; i < filters.size(); i++) {
      DataFilter df = filters.get(i);
      if (df == null || !df.hasValues()) {
        continue;
      }
      List<String> eventTypes = df.values().stream().map(DataFilterValue::value).toList();
      String evParam = "svf_cev_" + i;
      params.put(evParam, eventTypes);
      intersectBlocks.add(
          "SELECT sample_unique_id FROM sample_derived WHERE patient_unique_id IN ("
              + "SELECT patient_unique_id FROM clinical_event_data_derived WHERE "
              + studyScope
              + "event_type IN (:"
              + evParam
              + "))");
    }
  }

  private static void appendPatientTreatmentFilters(
      List<String> intersectBlocks,
      AndedPatientTreatmentFilters patientTreatmentFilters,
      List<String> studyIds,
      Map<String, Object> params) {
    String studyScope = studyIds.isEmpty() ? "" : "cancer_study_identifier IN (:svf_studyIds) AND ";
    List<OredPatientTreatmentFilters> andGroups = patientTreatmentFilters.filters();
    for (int i = 0; i < andGroups.size(); i++) {
      OredPatientTreatmentFilters orGroup = andGroups.get(i);
      if (orGroup == null || !orGroup.hasFilters()) {
        continue;
      }
      List<String> treatments =
          orGroup.filters().stream().map(PatientTreatmentFilter::treatment).toList();
      String ptxParam = "svf_ptx_" + i;
      params.put(ptxParam, treatments);
      intersectBlocks.add(
          "SELECT sample_unique_id FROM sample_derived WHERE patient_unique_id IN ("
              + "SELECT patient_unique_id FROM clinical_event_data_derived WHERE "
              + studyScope
              + "lower(event_type) = 'treatment' AND key = 'AGENT' AND value IN (:"
              + ptxParam
              + "))");
    }
  }

  public static String buildNumericalDataFilterSql(
      String columnExpr, List<DataFilterValue> values, String prefix, Map<String, Object> params) {
    String floatCast = castStringValueToFloatSql(columnExpr);
    List<String> orBranches = new ArrayList<>(values.size());

    for (int i = 0; i < values.size(); i++) {
      DataFilterValue v = values.get(i);
      List<String> andParts = new ArrayList<>(3);
      if (v.isNA()) {
        andParts.add("(" + isAttributeValueNaSql(columnExpr) + ")");
      } else if (v.value() != null) {
        String valParam = prefix + "_val_" + i;
        params.put(valParam, v.value());
        andParts.add(columnExpr + " ILIKE :" + valParam);
      }

      if (v.start() == null && v.end() == null) {
        if (andParts.isEmpty()) {
          andParts.add("1 = 1");
        }
      } else {
        if (v.start() != null && v.end() == null) {
          andParts.add("match(" + columnExpr + ", '^" + GT + "?=?[-+]?[0-9]*[.,]?[0-9]+$')");
        } else if (v.start() == null) {
          andParts.add("match(" + columnExpr + ", '^" + LT + "?=?[-+]?[0-9]*[.,]?[0-9]+$')");
        } else {
          andParts.add("match(" + columnExpr + ", '^[-+]?[0-9]*[.,]?[0-9]+$')");
        }

        if (v.start() != null && v.end() != null && v.start().compareTo(v.end()) == 0) {
          String startParam = prefix + "_start_" + i;
          params.put(startParam, v.start().doubleValue());
          andParts.add(
              "abs(minus("
                  + floatCast
                  + ", cast(:"
                  + startParam
                  + " AS float))) "
                  + LT
                  + " exp(-11)");
        } else {
          if (v.start() != null) {
            String startParam = prefix + "_start_" + i;
            params.put(startParam, v.start().doubleValue());
            andParts.add(floatCast + " " + GT + " cast(:" + startParam + " AS float)");
          }
          if (v.end() != null) {
            String endParam = prefix + "_end_" + i;
            params.put(endParam, v.end().doubleValue());
            andParts.add(floatCast + " " + LTE + " cast(:" + endParam + " AS float)");
          }
        }
      }
      orBranches.add("(" + String.join(" AND ", andParts) + ")");
    }
    return "(" + String.join(" OR ", orBranches) + ")";
  }

  public static String castStringValueToFloatSql(String attrExpr) {
    return "multiIf("
        + "NOT match("
        + attrExpr
        + ", '^["
        + GT
        + LT
        + "]?=?[-+]?[0-9]*[.,]?[0-9]+$'), NULL, "
        + "(startsWith("
        + attrExpr
        + ", '"
        + LTE
        + "') OR startsWith("
        + attrExpr
        + ", '"
        + GTE
        + "')), cast(substr("
        + attrExpr
        + ", 3) AS float), "
        + "startsWith("
        + attrExpr
        + ", '"
        + LT
        + "'), cast(substr("
        + attrExpr
        + ", 2) AS float) - exp(-10), "
        + "startsWith("
        + attrExpr
        + ", '"
        + GT
        + "'), cast(substr("
        + attrExpr
        + ", 2) AS float) + exp(-10), "
        + "cast("
        + attrExpr
        + ", 'Float64'))";
  }

  public static String isAttributeValueNaSql(String attrExpr) {
    return attrExpr
        + " = '' OR upperUTF8("
        + attrExpr
        + ") = 'NA' OR upperUTF8("
        + attrExpr
        + ") = 'NAN' OR upperUTF8("
        + attrExpr
        + ") = 'N/A'";
  }

  public static String normalizeAttributeValueSql(String attrExpr) {
    return "multiIf(" + isAttributeValueNaSql(attrExpr) + ", 'NA', " + attrExpr + ")";
  }
}
