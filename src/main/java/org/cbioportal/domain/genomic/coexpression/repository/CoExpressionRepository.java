package org.cbioportal.domain.genomic.coexpression.repository;

import java.util.List;
import java.util.stream.Stream;
import org.cbioportal.domain.genomic.coexpression.CoExpressionResult;

public interface CoExpressionRepository {

  List<CoExpressionResult> getCoExpressions(
      String cancerStudyIdentifierA,
      String profileTypeA,
      String cancerStudyIdentifierB,
      String profileTypeB,
      String hugoGeneSymbol,
      List<String> sampleUniqueIds,
      double threshold);

  Stream<CoExpressionResult> streamCoExpressions(
      String cancerStudyIdentifierA,
      String profileTypeA,
      String cancerStudyIdentifierB,
      String profileTypeB,
      String hugoGeneSymbol,
      List<String> sampleUniqueIds,
      double threshold);
}
