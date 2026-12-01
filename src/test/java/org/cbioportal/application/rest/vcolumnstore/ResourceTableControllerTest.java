package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.cbioportal.domain.resource.ResourceTableMetadataResult;
import org.cbioportal.domain.resource.ResourceTableQuery;
import org.cbioportal.domain.resource.ResourceTableRow;
import org.cbioportal.domain.resource.ResourceTableTab;
import org.cbioportal.domain.resource.ResourceTabsRequest;
import org.cbioportal.domain.resource.usecase.GetResourceTableDataUseCase;
import org.cbioportal.domain.resource.usecase.GetResourceTableMetadataUseCase;
import org.cbioportal.domain.resource.usecase.GetResourceTableTabsUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class ResourceTableControllerTest {

  private GetResourceTableTabsUseCase tabsUseCase;
  private GetResourceTableDataUseCase dataUseCase;
  private GetResourceTableMetadataUseCase metadataUseCase;
  private ResourceTableController controller;

  @BeforeEach
  void setUp() {
    tabsUseCase = mock(GetResourceTableTabsUseCase.class);
    dataUseCase = mock(GetResourceTableDataUseCase.class);
    metadataUseCase = mock(GetResourceTableMetadataUseCase.class);
    controller = new ResourceTableController(tabsUseCase, dataUseCase, metadataUseCase);
  }

  @Test
  void fetchResourceTableEndpointsDelegateToUseCases() {
    ResourceTabsRequest tabsReq = mock(ResourceTabsRequest.class);
    ResourceTableQuery query = mock(ResourceTableQuery.class);
    ResourceTableMetadataResult metaResult = mock(ResourceTableMetadataResult.class);

    when(tabsUseCase.execute(tabsReq)).thenReturn(List.of());
    when(dataUseCase.execute(query)).thenReturn(List.of());
    when(metadataUseCase.execute(query)).thenReturn(metaResult);

    ResponseEntity<List<ResourceTableTab>> tabsResp = controller.fetchResourceTableTabs(tabsReq);
    ResponseEntity<List<ResourceTableRow>> dataResp = controller.fetchResourceTableData(query);
    ResponseEntity<ResourceTableMetadataResult> metaResp =
        controller.fetchResourceTableMetadata(query);

    assertEquals(200, tabsResp.getStatusCode().value());
    assertEquals(200, dataResp.getStatusCode().value());
    assertEquals(metaResult, metaResp.getBody());
  }
}
