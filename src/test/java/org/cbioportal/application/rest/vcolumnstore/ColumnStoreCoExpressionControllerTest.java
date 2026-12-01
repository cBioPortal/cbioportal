package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.domain.genomic.coexpression.CoExpressionFilter;
import org.cbioportal.domain.genomic.coexpression.usecase.FetchCoExpressionsUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ColumnStoreCoExpressionControllerTest {

  private FetchCoExpressionsUseCase useCase;
  private ColumnStoreCoExpressionController controller;

  @BeforeEach
  void setUp() {
    useCase = mock(FetchCoExpressionsUseCase.class);
    controller = new ColumnStoreCoExpressionController(useCase);
  }

  @Test
  void fetchCoExpressionsHandlesNullGeneSampleListAndSampleIds() {
    when(useCase.execute(anyString(), anyString(), anyInt(), anyString(), anyDouble()))
        .thenReturn(List.of());
    when(useCase.execute(anyString(), anyString(), anyInt(), anyList(), anyDouble()))
        .thenReturn(List.of());

    var nullGene = new CoExpressionFilter(null, "sl1", null, null);
    assertEquals(0, controller.fetchCoExpressions("mpA", "mpB", nullGene, 0.3).getBody().size());

    var byList = new CoExpressionFilter(null, "sl1", 3417, null);
    assertEquals(
        200, controller.fetchCoExpressions("mpA", "mpB", byList, null).getStatusCode().value());

    var byIds = new CoExpressionFilter(List.of("s1"), null, 3417, null);
    assertEquals(
        200, controller.fetchCoExpressions("mpA", "mpB", byIds, 0.5).getStatusCode().value());
  }
}
