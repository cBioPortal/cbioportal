package org.cbioportal.domain.clinical.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;

public final class ClinicalAttributeUtil {

  private ClinicalAttributeUtil() {}

  public static CategorizedClinicalAttributeIds categorizeClinicalAttributes(
      List<ClinicalAttribute> clinicalAttributes) {
    if (clinicalAttributes == null || clinicalAttributes.isEmpty()) {
      return new CategorizedClinicalAttributeIds(List.of(), List.of(), List.of());
    }

    Map<String, List<ClinicalAttribute>> byId =
        clinicalAttributes.stream()
            .collect(
                Collectors.groupingBy(
                    ClinicalAttribute::attrId, LinkedHashMap::new, Collectors.toList()));

    Set<String> sampleAttributeIds = new LinkedHashSet<>();
    Set<String> patientAttributeIds = new LinkedHashSet<>();
    Set<String> conflictingAttributeIds = new LinkedHashSet<>();

    for (Map.Entry<String, List<ClinicalAttribute>> entry : byId.entrySet()) {
      String attrId = entry.getKey();
      boolean hasSample = false;
      boolean hasPatient = false;
      for (ClinicalAttribute attribute : entry.getValue()) {
        if (attribute.patientAttribute()) {
          hasPatient = true;
        } else {
          hasSample = true;
        }
      }
      if (hasSample && hasPatient) {
        conflictingAttributeIds.add(attrId);
      } else if (hasPatient) {
        patientAttributeIds.add(attrId);
      } else {
        sampleAttributeIds.add(attrId);
      }
    }

    return new CategorizedClinicalAttributeIds(
        List.copyOf(sampleAttributeIds),
        List.copyOf(patientAttributeIds),
        List.copyOf(conflictingAttributeIds));
  }

  /**
   * Normalizes boolean-like or case-variant categorical values (e.g., TRUE/True/true) into a
   * single bucket per attribute.
   */
  public static List<ClinicalDataCount> normalizeDataCounts(List<ClinicalDataCount> counts) {
    if (counts == null || counts.isEmpty()) {
      return List.of();
    }
    Map<String, String> canonicalValueByUpper = new LinkedHashMap<>(counts.size());
    Map<String, Integer> sumByUpper = new LinkedHashMap<>(counts.size());
    String attrId = counts.getFirst().attributeId();

    for (ClinicalDataCount c : counts) {
      String val = c.value() == null ? "NA" : c.value();
      String key = val.toUpperCase();
      if ("TRUE".equals(key) || "FALSE".equals(key) || "YES".equals(key) || "NO".equals(key)) {
        canonicalValueByUpper.putIfAbsent(key, capitalizeWord(key));
      } else {
        canonicalValueByUpper.putIfAbsent(key, val);
      }
      sumByUpper.merge(key, c.count(), Integer::sum);
    }

    List<ClinicalDataCount> normalized = new ArrayList<>(sumByUpper.size());
    for (Map.Entry<String, Integer> entry : sumByUpper.entrySet()) {
      normalized.add(
          new ClinicalDataCount(
              attrId, canonicalValueByUpper.get(entry.getKey()), entry.getValue()));
    }
    return List.copyOf(normalized);
  }

  /**
   * Restores 'NA' counts for requested attributes that returned zero non-NA rows in the filtered
   * cohort.
   */
  public static List<ClinicalDataCountItem> addClinicalDataCountsForMissingAttributes(
      List<ClinicalDataCountItem> existingItems,
      List<ClinicalAttribute> attributes,
      int filteredSampleCount,
      int filteredPatientCount) {
    Set<String> presentAttrIds =
        existingItems.stream().map(ClinicalDataCountItem::attributeId).collect(Collectors.toSet());

    CategorizedClinicalAttributeIds categorized = categorizeClinicalAttributes(attributes);
    Set<String> patientOnlySet = Set.copyOf(categorized.patientAttributeIds());

    List<ClinicalDataCountItem> merged = new ArrayList<>(existingItems);
    Set<String> added = new LinkedHashSet<>();

    for (ClinicalAttribute attr : attributes) {
      String attrId = attr.attrId();
      if (!presentAttrIds.contains(attrId) && added.add(attrId)) {
        int naCount =
            patientOnlySet.contains(attrId) ? filteredPatientCount : filteredSampleCount;
        if (naCount > 0) {
          merged.add(
              new ClinicalDataCountItem(
                  attrId, List.of(new ClinicalDataCount(attrId, "NA", naCount))));
        } else {
          merged.add(new ClinicalDataCountItem(attrId, List.of()));
        }
      }
    }
    return List.copyOf(merged);
  }

  /**
   * Merges multiple ClinicalDataCountItem entries with the same attributeId (e.g., from sample and
   * conflicting UNION branches).
   */
  public static List<ClinicalDataCountItem> mergeClinicalDataCounts(
      List<ClinicalDataCountItem> items) {
    if (items == null || items.isEmpty()) {
      return List.of();
    }
    Map<String, List<ClinicalDataCount>> countsByAttr = new LinkedHashMap<>();
    for (ClinicalDataCountItem item : items) {
      countsByAttr
          .computeIfAbsent(item.attributeId(), k -> new ArrayList<>())
          .addAll(item.counts());
    }
    List<ClinicalDataCountItem> result = new ArrayList<>(countsByAttr.size());
    for (Map.Entry<String, List<ClinicalDataCount>> entry : countsByAttr.entrySet()) {
      result.add(
          new ClinicalDataCountItem(entry.getKey(), normalizeDataCounts(entry.getValue())));
    }
    return List.copyOf(result);
  }

  private static String capitalizeWord(String upper) {
    return upper.charAt(0) + upper.substring(1).toLowerCase();
  }

  public record CategorizedClinicalAttributeIds(
      List<String> sampleAttributeIds,
      List<String> patientAttributeIds,
      List<String> conflictingAttributeIds) {}
}