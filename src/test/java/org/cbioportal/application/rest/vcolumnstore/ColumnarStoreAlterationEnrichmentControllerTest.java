package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.domain.genomic.alteration.EnrichmentType;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCaseIdentifier;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCasesGroupAndAlterationTypeFilter;
import org.cbioportal.domain.genomic.alteration.MolecularProfileCasesGroupFilter;
import org.cbioportal.domain.genomic.alteration.usecase.GetAlterationEnrichmentsUseCase;
import org.junit.jupiter.api.Test;

class ColumnarStoreAlterationEnrichmentControllerTest {

  @Test
  void fetchAlterationEnrichmentsHandlesGroupsAndNullFilter() {
    GetAlterationEnrichmentsUseCase useCase = mock(GetAlterationEnrichmentsUseCase.class);
    when(useCase.execute(any(), eq(EnrichmentType.SAMPLE), any())).thenReturn(List.of());

    var controller = new ColumnarStoreAlterationEnrichmentController(useCase);

    var group =
        new MolecularProfileCasesGroupFilter(
            "g1", List.of(new MolecularProfileCaseIdentifier("mp1", "s1")));
    var filter = new MolecularProfileCasesGroupAndAlterationTypeFilter(null, List.of(group));

    assertEquals(
        200,
        controller
            .fetchAlterationEnrichments(EnrichmentType.SAMPLE, filter)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        controller.fetchAlterationEnrichments(EnrichmentType.SAMPLE, null).getStatusCode().value());
  }
}
