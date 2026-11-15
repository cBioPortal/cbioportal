package org.cbioportal.domain.genomic.alteration.usecase;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import org.cbioportal.domain.common.exception.MolecularProfileNotFoundException;
import org.cbioportal.domain.gene.GenePanelMapping;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;
import org.cbioportal.domain.genomic.alteration.AlterationEnrichment;
import org.cbioportal.domain.genomic.alteration.CountSummary;
import org.cbioportal.domain.genomic.alteration.EnrichmentType;
import org.cbioportal.domain.genomic.alteration.EntityToPanel;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCaseIdentifier;
import org.cbioportal.domain.genomic.alteration.repository.AlterationRepository;
import org.cbioportal.domain.genomic.alteration.util.AlterationEnrichmentScoreUtil;
import org.cbioportal.domain.profile.repository.MolecularProfileRepository;
import org.cbioportal.domain.studyview.AlterationFilter;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

@Service
public class GetAlterationEnrichmentsUseCase {

  private final AlterationRepository alterationRepository;
  private final MolecularProfileRepository molecularProfileRepository;
  private final AsyncTaskExecutor threadPoolTaskExecutor;

  private record GroupAlterationCounts(String groupName, List<AlterationCountByGene> counts) {}

  private record CaseAndProfileSet(Set<String> caseIds, Set<String> molecularProfileIds) {}

  public GetAlterationEnrichmentsUseCase(
      AlterationRepository alterationRepository,
      MolecularProfileRepository molecularProfileRepository,
      AsyncTaskExecutor threadPoolTaskExecutor) {
    this.alterationRepository = alterationRepository;
    this.molecularProfileRepository = molecularProfileRepository;
    this.threadPoolTaskExecutor = threadPoolTaskExecutor;
  }

  public List<AlterationEnrichment> execute(
      Map<String, List<MolecularProfileCaseIdentifier>> identifiersByGroup,
      EnrichmentType enrichmentType,
      AlterationFilter alterationFilter) {
    if (identifiersByGroup == null || identifiersByGroup.isEmpty()) {
      return List.of();
    }

    Map<String, String> profileToStudyMap =
        molecularProfileRepository.getAllMolecularProfileIdToStudyIdMap();
    Map<String, List<GenePanelMapping>> panelToGenesMap =
        alterationRepository.getGenePanelsToGenes();

    List<GroupAlterationCounts> groupResults =
        identifiersByGroup.entrySet().stream()
            .map(
                entry ->
                    threadPoolTaskExecutor.submit(
                        () ->
                            fetchAlterationCountByGeneByGroup(
                                entry.getKey(),
                                entry.getValue(),
                                enrichmentType,
                                alterationFilter,
                                profileToStudyMap,
                                panelToGenesMap)))
            .map(
                future -> {
                  try {
                    return future.get();
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted during alteration enrichment", e);
                  } catch (ExecutionException e) {
                    if (e.getCause() instanceof RuntimeException re) {
                      throw re;
                    }
                    throw new IllegalStateException("Failed alteration enrichment task", e);
                  }
                })
            .toList();

    Map<String, List<CountSummary>> summariesBySymbol = new LinkedHashMap<>();
    Map<String, Integer> entrezBySymbol = new HashMap<>();

    for (GroupAlterationCounts groupResult : groupResults) {
      String groupName = groupResult.groupName();
      for (AlterationCountByGene count : groupResult.counts()) {
        String symbol = count.hugoGeneSymbol();
        if (count.entrezGeneId() != 0) {
          entrezBySymbol.put(symbol, count.entrezGeneId());
        } else {
          entrezBySymbol.putIfAbsent(symbol, 0);
        }
        summariesBySymbol
            .computeIfAbsent(symbol, k -> new ArrayList<>())
            .add(
                new CountSummary(
                    groupName, count.numberOfAlteredCases(), count.numberOfProfiledCases()));
      }
    }

    Set<String> allGroups = identifiersByGroup.keySet();
    List<AlterationEnrichment> enrichments = new ArrayList<>();

    for (Map.Entry<String, List<CountSummary>> entry : summariesBySymbol.entrySet()) {
      String symbol = entry.getKey();
      List<CountSummary> counts = entry.getValue();
      boolean anyAltered = counts.stream().anyMatch(c -> c.alteredCount() > 0);
      if (!anyAltered) {
        continue;
      }

      List<CountSummary> completeCounts = fillMissingGroupCounts(counts, allGroups);
      AlterationEnrichment draft =
          new AlterationEnrichment(
              entrezBySymbol.getOrDefault(symbol, 0), symbol, 0.0, null, completeCounts);
      double pValue = AlterationEnrichmentScoreUtil.calculateEnrichmentScore(draft);
      enrichments.add(draft.withCountsAndPValue(completeCounts, pValue));
    }

    return List.copyOf(enrichments);
  }

  private GroupAlterationCounts fetchAlterationCountByGeneByGroup(
      String groupName,
      List<MolecularProfileCaseIdentifier> identifiers,
      EnrichmentType enrichmentType,
      AlterationFilter alterationFilter,
      Map<String, String> profileToStudyMap,
      Map<String, List<GenePanelMapping>> panelToGenesMap) {
    CaseAndProfileSet extracted =
        extractCaseIdsAndProfiles(identifiers, profileToStudyMap);

    Map<String, List<String>> panelComboToEntities =
        buildPanelCombinationToEntityMapping(
            extracted.caseIds(), extracted.molecularProfileIds(), enrichmentType);

    Map<String, AlterationCountByGene> alteredCounts =
        fetchAlteredCounts(extracted, enrichmentType, alterationFilter);

    Map<String, AlterationCountByGene> profiledCounts =
        calculateProfiledCasesPerGene(panelComboToEntities, panelToGenesMap);

    for (Map.Entry<String, AlterationCountByGene> entry : profiledCounts.entrySet()) {
      AlterationCountByGene altered = alteredCounts.get(entry.getKey());
      if (altered != null) {
        entry.setValue(
            entry
                .getValue()
                .withAlteredCases(altered.numberOfAlteredCases(), altered.entrezGeneId()));
      }
    }

    return new GroupAlterationCounts(groupName, List.copyOf(profiledCounts.values()));
  }

  private Map<String, List<String>> buildPanelCombinationToEntityMapping(
      Set<String> entityUniqueIds, Set<String> profileIds, EnrichmentType enrichmentType) {
    List<EntityToPanel> mappings =
        alterationRepository.getEntityToGenePanels(
            List.copyOf(entityUniqueIds), List.copyOf(profileIds), enrichmentType);

    Map<String, Set<String>> panelsByEntity =
        mappings.stream()
            .collect(
                Collectors.groupingBy(
                    EntityToPanel::entityUniqueId,
                    Collectors.mapping(EntityToPanel::genePanelId, Collectors.toSet())));

    return panelsByEntity.keySet().stream()
        .collect(
            Collectors.groupingBy(
                entityId -> String.join(",", panelsByEntity.get(entityId))));
  }

  private Map<String, AlterationCountByGene> fetchAlteredCounts(
      CaseAndProfileSet extracted,
      EnrichmentType enrichmentType,
      AlterationFilter alterationFilter) {
    List<AlterationCountByGene> rawCounts =
        enrichmentType == EnrichmentType.SAMPLE
            ? alterationRepository.getAlterationCountByGeneGivenSamplesAndMolecularProfiles(
                extracted.caseIds(), extracted.molecularProfileIds(), alterationFilter)
            : alterationRepository.getAlterationCountByGeneGivenPatientsAndMolecularProfiles(
                extracted.caseIds(), extracted.molecularProfileIds(), alterationFilter);

    Map<String, AlterationCountByGene> bySymbol = new HashMap<>(rawCounts.size());
    for (AlterationCountByGene item : rawCounts) {
      bySymbol.merge(item.hugoGeneSymbol(), item, AlterationCountByGene::mergeCountsWith);
    }
    return bySymbol;
  }

  private static Map<String, AlterationCountByGene> calculateProfiledCasesPerGene(
      Map<String, List<String>> panelComboToEntities,
      Map<String, List<GenePanelMapping>> panelToGenesMap) {
    Map<String, AlterationCountByGene> geneCounts = new HashMap<>();

    for (Map.Entry<String, List<String>> entry : panelComboToEntities.entrySet()) {
      int entityCount = entry.getValue().size();
      String[] panelIds = entry.getKey().split(",");

      Map<String, GenePanelMapping> unionGenes = new LinkedHashMap<>();
      for (String panelId : panelIds) {
        List<GenePanelMapping> panelGenes = panelToGenesMap.get(panelId);
        if (panelGenes != null) {
          for (GenePanelMapping gene : panelGenes) {
            unionGenes.putIfAbsent(gene.hugoGeneSymbol(), gene);
          }
        }
      }

      for (GenePanelMapping gene : unionGenes.values()) {
        String symbol = gene.hugoGeneSymbol();
        AlterationCountByGene delta =
            AlterationCountByGene.ofProfiledCases(symbol, gene.entrezGeneId(), entityCount);
        geneCounts.merge(symbol, delta, AlterationCountByGene::mergeCountsWith);
      }
    }
    return geneCounts;
  }

  private static CaseAndProfileSet extractCaseIdsAndProfiles(
      List<MolecularProfileCaseIdentifier> identifiers, Map<String, String> profileToStudyMap) {
    Set<String> caseIds = new HashSet<>(identifiers.size());
    Set<String> profileIds = new HashSet<>();
    for (MolecularProfileCaseIdentifier id : identifiers) {
      String studyId = profileToStudyMap.get(id.molecularProfileId());
      if (studyId == null) {
        throw new MolecularProfileNotFoundException(id.molecularProfileId());
      }
      caseIds.add(studyId + "_" + id.caseId());
      profileIds.add(id.molecularProfileId());
    }
    return new CaseAndProfileSet(caseIds, profileIds);
  }

  private static List<CountSummary> fillMissingGroupCounts(
      List<CountSummary> existing, Collection<String> allGroups) {
    if (existing.size() == allGroups.size()) {
      return existing;
    }
    Set<String> present =
        existing.stream().map(CountSummary::name).collect(Collectors.toSet());
    List<CountSummary> complete = new ArrayList<>(allGroups.size());
    complete.addAll(existing);
    for (String group : allGroups) {
      if (!present.contains(group)) {
        complete.add(new CountSummary(group, 0, 0));
      }
    }
    return List.copyOf(complete);
  }
}