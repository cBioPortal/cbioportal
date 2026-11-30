package org.cbioportal.domain.genomic.alteration.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.studyview.AlterationFilter;
import org.cbioportal.domain.studyview.CnaAlterationType;
import org.cbioportal.domain.studyview.MutationEventType;
import org.cbioportal.domain.studyview.SelectionCriteria;

public final class AlterationFilterSqlBuilder {

  private AlterationFilterSqlBuilder() {}

  public static void appendMutationAlterationFilter(
      StringBuilder sql,
      Map<String, Object> params,
      AlterationFilter filter,
      String tableAliasPrefix) {
    if (filter == null) {
      return;
    }
    SelectionCriteria<MutationEventType> mutSelect = filter.mutationTypeSelection();
    if (mutSelect.hasNone()) {
      sql.append(" AND ").append(tableAliasPrefix).append("mutation_type = 'NA'");
    } else if (!mutSelect.hasAll()) {
      List<String> lowerTypes =
          mutSelect.values().stream().map(t -> t.name().toLowerCase()).toList();
      if (mutSelect.inverse()) {
        params.put("af_mutTypes", lowerTypes);
        sql.append(" AND lower(")
            .append(tableAliasPrefix)
            .append("mutation_type) NOT IN (:af_mutTypes)");
      } else {
        List<String> withNa = new ArrayList<>(lowerTypes.size() + 1);
        withNa.addAll(lowerTypes);
        withNa.add("na");
        params.put("af_mutTypes", withNa);
        sql.append(" AND lower(")
            .append(tableAliasPrefix)
            .append("mutation_type) IN (:af_mutTypes)");
      }
    }

    appendCustomAnnotationsFilter(sql, params, filter);
    appendMutationStatusFilter(sql, filter, tableAliasPrefix);
  }

  public static void appendCnaAlterationFilter(
      StringBuilder sql,
      Map<String, Object> params,
      AlterationFilter filter,
      String tableAliasPrefix) {
    if (filter == null) {
      return;
    }
    SelectionCriteria<CnaAlterationType> cnaSelect = filter.cnaEventTypeSelection();
    if (cnaSelect.hasNone()) {
      sql.append(" AND ").append(tableAliasPrefix).append("cna_alteration IS NULL");
    } else if (!cnaSelect.hasAll()) {
      List<String> codes = cnaSelect.values().stream().map(CnaAlterationType::code).toList();
      params.put("af_cnaCodes", codes);
      sql.append(" AND (")
          .append(tableAliasPrefix)
          .append("cna_alteration IN (:af_cnaCodes) OR ")
          .append(tableAliasPrefix)
          .append("cna_alteration IS NULL)");
    }

    appendCustomAnnotationsFilter(sql, params, filter);
  }

  public static void appendMutationStatusFilter(
      StringBuilder sql, AlterationFilter filter, String tableAliasPrefix) {
    if (filter == null) {
      return;
    }
    boolean allStatus =
        filter.includeGermline() && filter.includeSomatic() && filter.includeUnknownStatus();
    boolean noStatus =
        !filter.includeGermline() && !filter.includeSomatic() && !filter.includeUnknownStatus();

    if (noStatus) {
      sql.append(" AND ").append(tableAliasPrefix).append("mutation_status = 'NA'");
    } else if (!allStatus) {
      List<String> statusBranches = new ArrayList<>(3);
      String col = "lower(" + tableAliasPrefix + "mutation_status)";
      if (filter.includeGermline()) {
        statusBranches.add(col + " LIKE '%germline%'");
      }
      if (filter.includeSomatic()) {
        statusBranches.add(col + " = 'somatic'");
      }
      if (filter.includeUnknownStatus()) {
        statusBranches.add("(" + col + " != 'somatic' AND " + col + " NOT LIKE '%germline%')");
      }
      sql.append(" AND (").append(String.join(" OR ", statusBranches)).append(')');
    }
  }

  public static void appendCustomAnnotationsFilter(
      StringBuilder sql, Map<String, Object> params, AlterationFilter filter) {
    if (filter == null) {
      return;
    }
    boolean allDrivers =
        filter.includeDriver() && filter.includeVUS() && filter.includeUnknownOncogenicity();
    boolean noDrivers =
        !filter.includeDriver() && !filter.includeVUS() && !filter.includeUnknownOncogenicity();

    if (noDrivers) {
      sql.append(" AND driver_filter = 'NA'");
    } else if (!allDrivers) {
      List<String> driverBranches = new ArrayList<>(3);
      if (filter.includeDriver()) {
        driverBranches.add("lower(driver_filter) = 'putative_driver'");
      }
      if (filter.includeVUS()) {
        driverBranches.add("lower(driver_filter) = 'putative_passenger'");
      }
      if (filter.includeUnknownOncogenicity()) {
        driverBranches.add(
            "(driver_filter IS NULL OR lower(driver_filter) IN ('unknown', 'na', ''))");
      }
      sql.append(" AND (").append(String.join(" OR ", driverBranches)).append(')');
    }

    SelectionCriteria<String> tiers = filter.selectedTiers();
    boolean allTiers = tiers.hasAll() && filter.includeUnknownTier();
    boolean noTiers = tiers.hasNone() && !filter.includeUnknownTier();

    if (noTiers) {
      sql.append(" AND 1 = 0");
    } else if (!allTiers) {
      List<String> tierBranches = new ArrayList<>(2);
      if (tiers.values() != null && !tiers.values().isEmpty()) {
        params.put("af_selectedTiers", tiers.values());
        tierBranches.add("driver_tiers_filter IN (:af_selectedTiers)");
      }
      if (filter.includeUnknownTier()) {
        tierBranches.add(
            "(driver_tiers_filter IS NULL OR lower(driver_tiers_filter) IN ('', 'na', 'unknown'))");
      }
      if (!tierBranches.isEmpty()) {
        sql.append(" AND (").append(String.join(" OR ", tierBranches)).append(')');
      }
    }
  }
}
