package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public record AlterationFilter(
    Map<MutationEventType, Boolean> mutationEventTypes,
    Map<CnaAlterationType, Boolean> copyNumberAlterationEventTypes,
    Boolean structuralVariants,
    boolean includeDriver,
    boolean includeVUS,
    boolean includeUnknownOncogenicity,
    boolean includeGermline,
    boolean includeSomatic,
    boolean includeUnknownStatus,
    Map<String, Boolean> tiersBooleanMap,
    boolean includeUnknownTier)
    implements Serializable {

  public static final AlterationFilter DEFAULT_ALL =
      new AlterationFilter(
          Map.of(), Map.of(), true, true, true, true, true, true, true, Map.of(), true);

  public SelectionCriteria<MutationEventType> mutationTypeSelection() {
    if (mutationEventTypes == null
        || mutationEventTypes.isEmpty()
        || Boolean.TRUE.equals(mutationEventTypes.get(MutationEventType.any))
        || mutationEventTypes.entrySet().stream()
            .allMatch(
                e -> e.getKey() == MutationEventType.any || Boolean.TRUE.equals(e.getValue()))) {
      return SelectionCriteria.all();
    }
    if (Boolean.TRUE.equals(mutationEventTypes.get(MutationEventType.other))) {
      List<MutationEventType> unselected =
          mutationEventTypes.entrySet().stream()
              .filter(e -> !Boolean.TRUE.equals(e.getValue()))
              .map(Map.Entry::getKey)
              .toList();
      return SelectionCriteria.inverseOf(unselected);
    }
    List<MutationEventType> selected =
        mutationEventTypes.entrySet().stream()
            .filter(e -> Boolean.TRUE.equals(e.getValue()))
            .map(Map.Entry::getKey)
            .toList();
    return SelectionCriteria.byValues(selected);
  }

  public SelectionCriteria<CnaAlterationType> cnaEventTypeSelection() {
    if (copyNumberAlterationEventTypes == null
        || copyNumberAlterationEventTypes.isEmpty()
        || copyNumberAlterationEventTypes.values().stream().allMatch(Boolean.TRUE::equals)) {
      return SelectionCriteria.all();
    }
    List<CnaAlterationType> selected =
        copyNumberAlterationEventTypes.entrySet().stream()
            .filter(e -> Boolean.TRUE.equals(e.getValue()))
            .map(Map.Entry::getKey)
            .toList();
    return SelectionCriteria.byValues(selected);
  }

  public SelectionCriteria<String> selectedTiers() {
    if (tiersBooleanMap == null) {
      return SelectionCriteria.none();
    }
    if (tiersBooleanMap.isEmpty()
        || tiersBooleanMap.values().stream().allMatch(Boolean.TRUE::equals)) {
      return SelectionCriteria.all();
    }
    List<String> selected =
        tiersBooleanMap.entrySet().stream()
            .filter(e -> Boolean.TRUE.equals(e.getValue()))
            .map(Map.Entry::getKey)
            .toList();
    return SelectionCriteria.byValues(selected);
  }
}
