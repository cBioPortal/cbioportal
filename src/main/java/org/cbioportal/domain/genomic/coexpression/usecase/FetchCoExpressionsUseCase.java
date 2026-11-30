package org.cbioportal.domain.genomic.coexpression.usecase;

import java.util.List;
import java.util.stream.Stream;
import org.apache.commons.math3.distribution.TDistribution;
import org.cbioportal.domain.cohort.repository.SampleListRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.exception.GeneNotFoundException;
import org.cbioportal.domain.common.exception.MolecularProfileNotFoundException;
import org.cbioportal.domain.gene.Gene;
import org.cbioportal.domain.gene.repository.GeneRepository;
import org.cbioportal.domain.genomic.coexpression.CoExpression;
import org.cbioportal.domain.genomic.coexpression.CoExpressionResult;
import org.cbioportal.domain.genomic.coexpression.repository.CoExpressionRepository;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.profile.repository.MolecularProfileRepository;
import org.springframework.stereotype.Service;

/**
 * Pure domain CoExpression use case using MolecularProfileRepository, SampleListRepository, and
 * GeneRepository directly (zero legacy service dependencies, Invariant 11).
 */
@Service
public class FetchCoExpressionsUseCase {

  private final CoExpressionRepository coExpressionRepository;
  private final MolecularProfileRepository molecularProfileRepository;
  private final SampleListRepository sampleListRepository;
  private final GeneRepository geneRepository;

  public FetchCoExpressionsUseCase(
      CoExpressionRepository coExpressionRepository,
      MolecularProfileRepository molecularProfileRepository,
      SampleListRepository sampleListRepository,
      GeneRepository geneRepository) {
    this.coExpressionRepository = coExpressionRepository;
    this.molecularProfileRepository = molecularProfileRepository;
    this.sampleListRepository = sampleListRepository;
    this.geneRepository = geneRepository;
  }

  public List<CoExpression> execute(
      String molecularProfileIdA,
      String molecularProfileIdB,
      int entrezGeneId,
      String sampleListId,
      double threshold) {
    List<String> sampleIds = sampleListRepository.getAllSampleIdsInSampleList(sampleListId);
    if (sampleIds.isEmpty()) {
      return List.of();
    }
    return execute(molecularProfileIdA, molecularProfileIdB, entrezGeneId, sampleIds, threshold);
  }

  public List<CoExpression> execute(
      String molecularProfileIdA,
      String molecularProfileIdB,
      int entrezGeneId,
      List<String> sampleIds,
      double threshold) {
    try (Stream<CoExpression> stream =
        stream(molecularProfileIdA, molecularProfileIdB, entrezGeneId, sampleIds, threshold)) {
      return stream.toList();
    }
  }

  public Stream<CoExpression> stream(
      String molecularProfileIdA,
      String molecularProfileIdB,
      int entrezGeneId,
      List<String> sampleIds,
      double threshold) {
    if (sampleIds == null || sampleIds.isEmpty()) {
      return Stream.empty();
    }

    MolecularProfile profileA =
        molecularProfileRepository
            .getMolecularProfile(molecularProfileIdA, ProjectionType.ID)
            .orElseThrow(() -> new MolecularProfileNotFoundException(molecularProfileIdA));
    String studyIdA = profileA.studyId();
    String profileTypeA = molecularProfileIdA.substring(studyIdA.length() + 1);

    String studyIdB;
    String profileTypeB;
    if (molecularProfileIdA.equals(molecularProfileIdB)) {
      studyIdB = studyIdA;
      profileTypeB = profileTypeA;
    } else {
      MolecularProfile profileB =
          molecularProfileRepository
              .getMolecularProfile(molecularProfileIdB, ProjectionType.ID)
              .orElseThrow(() -> new MolecularProfileNotFoundException(molecularProfileIdB));
      studyIdB = profileB.studyId();
      profileTypeB = molecularProfileIdB.substring(studyIdB.length() + 1);
    }

    Gene gene =
        geneRepository
            .getGeneByEntrezGeneId(entrezGeneId)
            .orElseThrow(() -> new GeneNotFoundException(String.valueOf(entrezGeneId)));

    List<String> sampleUniqueIds =
        sampleIds.stream().map(sampleId -> studyIdA + "_" + sampleId).toList();

    return coExpressionRepository
        .streamCoExpressions(
            studyIdA,
            profileTypeA,
            studyIdB,
            profileTypeB,
            gene.hugoGeneSymbol(),
            sampleUniqueIds,
            threshold)
        .map(FetchCoExpressionsUseCase::toDomainModel);
  }

  private static CoExpression toDomainModel(CoExpressionResult result) {
    Double corr = result.spearmansCorrelation();
    Double pValue = corr != null ? computePValue(corr, result.numSamples()) : null;
    return CoExpression.forGene(result.entrezGeneId(), corr, pValue);
  }

  static double computePValue(double r, int n) {
    if (n <= 2) {
      return 1.0;
    }
    double rSquared = r * r;
    if (rSquared >= 1.0) {
      return 0.0;
    }
    double t = r * Math.sqrt((n - 2.0) / (1.0 - rSquared));
    TDistribution tDist = new TDistribution((double) n - 2);
    return 2.0 * tDist.cumulativeProbability(-Math.abs(t));
  }
}
