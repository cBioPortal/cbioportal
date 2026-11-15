package org.cbioportal.domain.resource;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.cbioportal.domain.cohort.PatientIdentifier;
import org.cbioportal.domain.cohort.SampleIdentifier;

/**
 * Turns (studyId, stableId) identifier pairs into the two array forms the resource SQL needs.
 */
final class ResourceCohort {

  private ResourceCohort() {}

  static String[] sampleIds(List<SampleIdentifier> identifiers) {
    return distinct(identifiers, SampleIdentifier::sampleId);
  }

  static String[] sampleTuples(List<SampleIdentifier> identifiers) {
    return distinct(identifiers, SampleIdentifier::toCompositeClickHouseKey);
  }

  static String[] patientIds(List<PatientIdentifier> identifiers) {
    return distinct(identifiers, PatientIdentifier::patientId);
  }

  static String[] patientTuples(List<PatientIdentifier> identifiers) {
    return distinct(identifiers, PatientIdentifier::toCompositeClickHouseKey);
  }

  static boolean spansMultipleStudies(List<String> studyIds) {
    return studyIds != null && new LinkedHashSet<>(studyIds).size() > 1;
  }

  private static <T> String[] distinct(List<T> identifiers, Function<T, String> extractor) {
    if (identifiers == null || identifiers.isEmpty()) {
      return new String[0];
    }
    Set<String> values = new LinkedHashSet<>(identifiers.size());
    for (T identifier : identifiers) {
      if (identifier == null) {
        continue;
      }
      String value = extractor.apply(identifier);
      if (value != null) {
        values.add(value);
      }
    }
    return values.toArray(new String[0]);
  }
}