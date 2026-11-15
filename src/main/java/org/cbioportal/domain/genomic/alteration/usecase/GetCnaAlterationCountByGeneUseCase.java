package org.cbioportal.domain.genomic.alteration.usecase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.assay.usecase.GetFilteredMolecularProfilesByAlterationType;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.genomic.alteration.repository.AlterationRepository;
import org.cbioportal.domain.genomic.cna.CopyNumberCountByGene;
import org.cbioportal.domain.genomic.cna.GisticPeak;
import org.cbioportal.domain.genomic.cna.repository.CnaRepository;
import org.cbioportal.domain.profile.AlterationType;
import org.cbioportal.domain.study.usecase.GetFilteredStudyIdsUseCase;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetCnaAlterationCountByGeneUseCase extends AbstractAlterationCountByGeneUseCase {

  private final GetFilteredStudyIdsUseCase getFilteredStudyIdsUseCase;
  private final CnaRepository cnaRepository;

  private record GeneAlterationKey(String hugoGeneSymbol, int alteration) {}

  public GetCnaAlterationCountByGeneUseCase(
      AlterationRepository alterationRepository,
      GetFilteredMolecularProfilesByAlterationType getFilteredMolecularProfilesByAlterationType,
      GetFilteredStudyIdsUseCase getFilteredStudyIdsUseCase,
      CnaRepository cnaRepository) {
    super(alterationRepository, getFilteredMolecularProfilesByAlterationType);
    this.getFilteredStudyIdsUseCase = getFilteredStudyIdsUseCase;
    this.cnaRepository = cnaRepository;
  }

  public List<CopyNumberCountByGene> execute(StudyViewFilterContext studyViewFilterContext) {
    List<CopyNumberCountByGene> rawCna = alterationRepository.getCnaGenes(studyViewFilterContext);
    List<CopyNumberCountByGene> combined = combineConflictingSymbols(rawCna);
    ProfiledMetadata meta =
        loadProfiledMetadata(studyViewFilterContext, AlterationType.COPY_NUMBER_ALTERATION);
    Map<GeneAlterationKey, Double> gisticQValues = loadGisticQValues(studyViewFilterContext);

    return combined.stream()
        .map(
            item -> {
              String symbol = item.hugoGeneSymbol();
              CopyNumberCountByGene enriched =
                  item.withProfiledData(
                      meta.totalProfiledForGene(symbol), meta.panelsForGene(symbol));
              Double qVal =
                  gisticQValues.get(new GeneAlterationKey(symbol, item.alteration()));
              return qVal != null ? enriched.withQValue(qVal) : enriched;
            })
        .toList();
  }

  private static List<CopyNumberCountByGene> combineConflictingSymbols(
      List<CopyNumberCountByGene> counts) {
    Map<GeneAlterationKey, CopyNumberCountByGene> byKey = new LinkedHashMap<>();
    for (CopyNumberCountByGene item : counts) {
      GeneAlterationKey key = new GeneAlterationKey(item.hugoGeneSymbol(), item.alteration());
      byKey.merge(key, item, CopyNumberCountByGene::mergeCountsWith);
    }
    return List.copyOf(byKey.values());
  }

  private Map<GeneAlterationKey, Double> loadGisticQValues(
      StudyViewFilterContext studyViewFilterContext) {
    List<String> distinctStudyIds = getFilteredStudyIdsUseCase.execute(studyViewFilterContext);
    if (distinctStudyIds.size() != 1) {
      return Map.of();
    }
    String studyId = distinctStudyIds.getFirst();
    List<GisticPeak> peaks =
        cnaRepository.getSignificantCopyNumberRegions(
            studyId, ProjectionType.SUMMARY, 0, 0, null, "ASC");
    if (peaks.isEmpty()) {
      return Map.of();
    }

    Map<GeneAlterationKey, Double> qValues = new LinkedHashMap<>();
    for (GisticPeak peak : peaks) {
      int alterationCode = peak.amp() ? 2 : -2;
      for (Gene gene : peak.genes()) {
        GeneAlterationKey key = new GeneAlterationKey(gene.hugoGeneSymbol(), alterationCode);
        qValues.merge(key, peak.qValue(), Math::min);
      }
    }
    return Map.copyOf(qValues);
  }
}