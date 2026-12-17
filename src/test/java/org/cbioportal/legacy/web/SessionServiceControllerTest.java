package org.cbioportal.legacy.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.cbioportal.legacy.service.VirtualStudyService;
import org.cbioportal.legacy.service.util.SessionServiceConfig;
import org.cbioportal.legacy.service.util.SessionServiceRequestHandler;
import org.cbioportal.legacy.utils.removeme.Session;
import org.cbioportal.legacy.web.parameter.CustomGeneListData;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.HttpClientErrorException;

public class SessionServiceControllerTest {

  private static final String USER = "user@example.org";
  private static final String MISSING_ID = "000000000000000000000000";

  private SessionServiceRequestHandler sessionServiceRequestHandler;
  private SessionServiceController controller;

  @Before
  public void setUp() throws Exception {
    sessionServiceRequestHandler = mock(SessionServiceRequestHandler.class);
    when(sessionServiceRequestHandler.isSessionServiceEnabled()).thenReturn(true);
    controller =
        new SessionServiceController(
            sessionServiceRequestHandler,
            new SessionServiceConfig().sessionServiceObjectMapper(),
            mock(VirtualStudyService.class));
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken(USER, null, "ROLE_USER"));
  }

  @After
  public void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void sessionServiceReturnsNotFound() throws Exception {
    when(sessionServiceRequestHandler.getSessionDataJson(any(), anyString()))
        .thenThrow(
            HttpClientErrorException.create(
                HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, null, null));
  }

  @Test
  public void updateUsersInMissingVirtualStudyReturnsNotFound() throws Exception {
    sessionServiceReturnsNotFound();
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.updateUsersInSession(
        Session.SessionType.virtual_study, MISSING_ID, Operation.add, response);

    assertEquals(HttpStatus.NOT_FOUND.value(), response.getStatus());
    verify(sessionServiceRequestHandler, never()).updateUsers(any(), anyString(), any());
  }

  @Test
  public void updateUsersInMissingCustomDataReturnsNotFound() throws Exception {
    sessionServiceReturnsNotFound();
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.updateUsersInSession(
        Session.SessionType.custom_data, MISSING_ID, Operation.delete, response);

    assertEquals(HttpStatus.NOT_FOUND.value(), response.getStatus());
    verify(sessionServiceRequestHandler, never()).updateUsers(any(), anyString(), any());
  }

  @Test
  public void updateUsersInMissingCustomGeneListReturnsNotFound() throws Exception {
    sessionServiceReturnsNotFound();
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.updateUsersInSession(
        Session.SessionType.custom_gene_list, MISSING_ID, Operation.add, response);

    assertEquals(HttpStatus.NOT_FOUND.value(), response.getStatus());
    verify(sessionServiceRequestHandler, never()).updateUsers(any(), anyString(), any());
  }

  @Test
  public void updateUsersInExistingCustomGeneListAddsUserAndReturnsOk() throws Exception {
    String id = "5e9f8a1b2c3d4e5f6a7b8c9d";
    when(sessionServiceRequestHandler.getSessionDataJson(Session.SessionType.custom_gene_list, id))
        .thenReturn(
            "{\"id\":\""
                + id
                + "\",\"type\":\"custom_gene_list\",\"source\":\"cbioportal\","
                + "\"data\":{\"name\":\"my genes\",\"geneList\":[\"TP53\"],"
                + "\"users\":[\"owner@example.org\"]}}");
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.updateUsersInSession(
        Session.SessionType.custom_gene_list, id, Operation.add, response);

    assertEquals(HttpStatus.OK.value(), response.getStatus());
    ArgumentCaptor<CustomGeneListData> payload = ArgumentCaptor.forClass(CustomGeneListData.class);
    verify(sessionServiceRequestHandler)
        .updateUsers(eq(Session.SessionType.custom_gene_list), eq(id), payload.capture());
    assertTrue(payload.getValue().getUsers().contains(USER));
    assertTrue(payload.getValue().getUsers().contains("owner@example.org"));
  }
}
