package org.cbioportal.domain.clinical.util;

import com.datumbox.framework.common.dataobjects.AssociativeArray;
import com.datumbox.framework.common.dataobjects.DataTable2D;
import com.datumbox.framework.common.dataobjects.FlatDataCollection;
import com.datumbox.framework.common.dataobjects.TransposeDataCollection;
import com.datumbox.framework.core.statistics.distributions.ContinuousDistributions;
import com.datumbox.framework.core.statistics.nonparametrics.independentsamples.Chisquare;
import com.datumbox.framework.core.statistics.nonparametrics.independentsamples.KruskalWallis;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.clinical.ClinicalDataCountItem;
import org.cbioportal.domain.clinical.ClinicalDataEnrichment;
import org.cbioportal.domain.clinical.EnrichmentTestMethod;

public final class ClinicalDataEnrichmentUtil {

  private ClinicalDataEnrichmentUtil() {}

  public record GroupNumericalData(Map<String, List<Double>> valuesByAttribute) {}

  public record GroupCategoricalCounts(Map<String, ClinicalDataCountItem> countsByAttribute) {}

  private record KruskalWallisTestData(
      TransposeDataCollection transposeCollection, Set<Double> distinctValues) {}

  private record ChiSquaredTestData(DataTable2D dataTable, Set<String> allCategories) {}

  public static List<ClinicalDataEnrichment> performKruskalWallisTest(
      List<ClinicalAttribute> numericalAttributes,
      List<GroupNumericalData> dataByGroup) {
    List<ClinicalDataEnrichment> enrichments = new ArrayList<>();

    for (ClinicalAttribute clinicalAttribute : numericalAttributes) {
      String attributeId = clinicalAttribute.attrId();
      KruskalWallisTestData testData = buildKruskalWallisTestData(attributeId, dataByGroup);

      if (testData.transposeCollection().keySet().size() > 1
          && testData.distinctValues().size() > 1) {
        double pValue = KruskalWallis.getPvalue(testData.transposeCollection());
        if (!Double.isNaN(pValue)) {
          int groupCount = testData.transposeCollection().keySet().size();
          EnrichmentTestMethod method =
              groupCount == 2 ? EnrichmentTestMethod.WILCOXON : EnrichmentTestMethod.KRUSKAL_WALLIS;
          double score = ContinuousDistributions.chisquareInverseCdf(pValue, groupCount - 1);
          enrichments.add(
              new ClinicalDataEnrichment(clinicalAttribute, score, method, pValue));
        }
      }
    }
    return enrichments;
  }

  public static List<ClinicalDataEnrichment> performChiSquaredTest(
      List<ClinicalAttribute> categoricalAttributes,
      List<GroupCategoricalCounts> countsByGroup) {
    List<ClinicalDataEnrichment> enrichments = new ArrayList<>();

    for (ClinicalAttribute clinicalAttribute : categoricalAttributes) {
      String attributeId = clinicalAttribute.attrId();
      ChiSquaredTestData testData = buildChiSquaredTestData(attributeId, countsByGroup);

      if (testData.allCategories().size() > 1
          && testData.dataTable().size() > 1
          && testData.dataTable().isValid()) {
        double pValue = Chisquare.getPvalue(testData.dataTable());
        double score = Chisquare.getScoreValue(testData.dataTable());
        enrichments.add(
            new ClinicalDataEnrichment(
                clinicalAttribute, score, EnrichmentTestMethod.CHI_SQUARED, pValue));
      }
    }
    return enrichments;
  }

  private static KruskalWallisTestData buildKruskalWallisTestData(
      String attributeId, List<GroupNumericalData> dataByGroup) {
    TransposeDataCollection transposeCollection = new TransposeDataCollection();
    Set<Double> distinctValues = new HashSet<>();
    int groupIndex = 0;

    for (GroupNumericalData groupData : dataByGroup) {
      List<Double> values = groupData.valuesByAttribute().get(attributeId);
      if (values != null && !values.isEmpty()) {
        Collection<Object> objectValues = new ArrayList<>(values);
        transposeCollection.put(groupIndex++, new FlatDataCollection(objectValues));
        distinctValues.addAll(values);
      }
    }
    return new KruskalWallisTestData(transposeCollection, distinctValues);
  }

  private static ChiSquaredTestData buildChiSquaredTestData(
      String attributeId, List<GroupCategoricalCounts> countsByGroup) {
    Set<String> allCategories = new HashSet<>();
    for (GroupCategoricalCounts groupData : countsByGroup) {
      ClinicalDataCountItem countItem = groupData.countsByAttribute().get(attributeId);
      if (countItem != null) {
        for (ClinicalDataCount item : countItem.counts()) {
          allCategories.add(item.value());
        }
      }
    }

    DataTable2D dataTable = new DataTable2D();
    int groupIndex = 0;
    for (GroupCategoricalCounts groupData : countsByGroup) {
      Map<String, Integer> counts = new HashMap<>();
      ClinicalDataCountItem countItem = groupData.countsByAttribute().get(attributeId);
      if (countItem != null) {
        for (ClinicalDataCount item : countItem.counts()) {
          counts.put(item.value(), item.count());
        }
      }

      AssociativeArray categoryCounts = new AssociativeArray();
      boolean hasNonZeroCount = false;
      for (String category : allCategories) {
        int count = counts.getOrDefault(category, 0);
        categoryCounts.put(category, count);
        if (count > 0) {
          hasNonZeroCount = true;
        }
      }
      if (hasNonZeroCount) {
        dataTable.put(groupIndex++, categoryCounts);
      }
    }
    return new ChiSquaredTestData(dataTable, allCategories);
  }
}