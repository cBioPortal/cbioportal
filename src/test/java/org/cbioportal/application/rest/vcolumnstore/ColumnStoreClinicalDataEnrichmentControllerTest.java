package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.domain.clinical.GroupFilter;
import org.cbioportal.domain.clinical.usecase.FetchClinicalDataEnrichmentsUseCase;
import org.junit.jupiter.api.Test;

class ColumnStoreClinicalDataEnrichmentControllerTest {

  @Test
  void fetchClinicalEnrichmentsDelegatesToUseCase() {
    FetchClinicalDataEnrichmentsUseCase useCase = mock(FetchClinicalDataEnrichmentsUseCase.class);
    GroupFilter filter = mock(GroupFilter.class);
    when(useCase.execute(filter)).thenReturn(List.of());

    var controller = new ColumnStoreClinicalDataEnrichmentController(useCase);
    var resp = controller.fetchClinicalEnrichments(filter);

    assertEquals(200, resp.getStatusCode().value());
    assertEquals(0, resp.getBody().size());
  }
}
