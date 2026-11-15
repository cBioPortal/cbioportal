package org.cbioportal.domain.cohort;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.cbioportal.domain.common.StudyTokenUtils;

public record SampleFilter(
    List<SampleIdentifier> sampleIdentifiers,
    List<String> sampleListIds,
    List<String> uniqueSampleKeys)
    implements Serializable {

  public boolean hasSampleListIds() {
    return sampleListIds != null && !sampleListIds.isEmpty();
  }

  public ResolvedStudyAndSamples resolveStudyAndSampleIds() {
    if (sampleIdentifiers != null && !sampleIdentifiers.isEmpty()) {
      List<String> studyIds = new ArrayList<>(sampleIdentifiers.size());
      List<String> sampleIds = new ArrayList<>(sampleIdentifiers.size());
      Set<String> compositeKeys = new LinkedHashSet<>(sampleIdentifiers.size());
      for (SampleIdentifier id : sampleIdentifiers) {
        if (id != null && id.studyId() != null && id.sampleId() != null) {
          studyIds.add(id.studyId());
          sampleIds.add(id.sampleId());
          compositeKeys.add(id.toCompositeClickHouseKey());
        }
      }
      return new ResolvedStudyAndSamples(
          List.copyOf(studyIds), List.copyOf(sampleIds), List.copyOf(compositeKeys));
    }

    if (uniqueSampleKeys != null && !uniqueSampleKeys.isEmpty()) {
      List<String> studyIds = new ArrayList<>(uniqueSampleKeys.size());
      List<String> sampleIds = new ArrayList<>(uniqueSampleKeys.size());
      Set<String> compositeKeys = new LinkedHashSet<>(uniqueSampleKeys.size());
      for (String key : uniqueSampleKeys) {
        if (key != null && !key.isBlank()) {
          StudyTokenUtils.DecodedUniqueKey decoded = StudyTokenUtils.decodeBase64Key(key);
          studyIds.add(decoded.studyId());
          sampleIds.add(decoded.entityId());
          compositeKeys.add(decoded.studyId() + "_" + decoded.entityId());
        }
      }
      return new ResolvedStudyAndSamples(
          List.copyOf(studyIds), List.copyOf(sampleIds), List.copyOf(compositeKeys));
    }

    return new ResolvedStudyAndSamples(List.of(), List.of(), List.of());
  }

  public record ResolvedStudyAndSamples(
      List<String> studyIds,
      List<String> sampleIds,
      List<String> clickHouseCompositeKeys) {}
}