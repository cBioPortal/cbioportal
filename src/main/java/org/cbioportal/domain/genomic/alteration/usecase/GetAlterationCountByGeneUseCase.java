package org.cbioportal.domain.genomic.alteration.usecase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.cbioportal.domain.assay.usecase.GetFilteredMolecularProfilesByAlterationType;
import org.cbioportal.domain.genomic.alteration.AlterationCountByGene;
import org.cbioportal.domain.genomic.alteration.MutSigResult;
import org.cbioportal.domain.genomic.alteration.repository.AlterationRepository;
import org.cbioportal.domain.genomic.alteration.util.AlterationUtil;
import org.cbioportal.domain.profile.AlterationType;
import org.cbioportal.domain.study.usecase.GetFilteredStudyIdsUseCase;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.springframework.stereotype.Service;

@Service
public class GetAlterationCountByGeneUseCase extends AbstractAlterationCountByGeneUseCase {

  private final GetFilteredStudyIdsUseCase getFilteredStudyIdsUseCase;

  public GetAlterationCountByGeneUseCase(
      AlterationRepository alterationRepository,
      GetFilteredMolecularProfilesByAlterationType getFilteredMolecularProfilesByAlterationType,
      GetFilteredStudyIdsUseCase getFilteredStudyIdsUseCase) {
    super(alterationRepository, getFilteredMolecularProfilesByAlterationType);
    this.getFilteredStudyIdsUseCase = getFilteredStudyIdsUseCase;
  }

  public List<AlterationCountByGene> execute(
      StudyViewFilterContext studyViewFilterContext, AlterationType alterationType) {
    List<AlterationCountByGene> rawCounts =
        switch (alterationType) {
          case MUTATION_EXTENDED -> alterationRepository.getMutatedGenes(studyViewFilterContext);
          case STRUCTURAL_VARIANT ->
              alterationRepository.getStructuralVariantGenes(studyViewFilterContext);
          default ->
              throw new UnsupportedOperationException(
                  "AlterationType " + alterationType + " not supported.");
        };

    List<AlterationCountByGene> combined =
        AlterationUtil.combineAlterationCountsWithConflictingHugoSymbols(rawCounts);
    ProfiledMetadata meta = loadProfiledMetadata(studyViewFilterContext, alterationType);
    Map<String, Double> mutSigQValues = loadMutSigQValues(studyViewFilterContext);

    return combined.stream()
        .map(
            item -> {
              String symbol = item.hugoGeneSymbol();
              AlterationCountByGene enriched =
                  item.withProfiledData(
                      meta.totalProfiledForGene(symbol), meta.panelsForGene(symbol));
              Double qVal = mutSigQValues.get(symbol);
              return qVal != null ? enriched.withQValue(qVal) : enriched;
            })
        .toList();
  }

  private Map<String, Double> loadMutSigQValues(StudyViewFilterContext studyViewFilterContext) {
    List<String> distinctStudyIds = getFilteredStudyIdsUseCase.execute(studyViewFilterContext);
    if (distinctStudyIds.size() != 1) {
      return Map.of();
    }
    String studyId = distinctStudyIds.getFirst();
    List<MutSigResult> mutSigs =
        alterationRepository.getSignificantlyMutatedGenes(studyId, 0, 0, null, "ASC");
    Map<String, Double> qValueBySymbol = new LinkedHashMap<>(mutSigs.size());
    for (MutSigResult ms : mutSigs) {
      qValueBySymbol.putIfAbsent(ms.hugoGeneSymbol(), ms.qValue());
    }
    return Map.copyOf(qValueBySymbol);
  }
}
