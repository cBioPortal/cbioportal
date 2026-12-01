package org.cbioportal.application.rest.vcolumnstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ColumnStoreSessionControllerTest {

  private ColumnStoreSessionController controller;
  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    controller = new ColumnStoreSessionController("local", "", "");
    mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
  }

  @Test
  void comparisonSessionRoundTripViaMockMvc() throws Exception {
    String createJson =
        mockMvc
            .perform(
                post("/api/session/comparison_session")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"groups\":[{\"name\":\"Group A\"},{\"name\":\"Group B\"}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").isNotEmpty())
            .andExpect(jsonPath("$.type").value("comparison_session"))
            .andExpect(jsonPath("$.data.groups.length()").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();

    JsonNode node = objectMapper.readTree(createJson);
    String id = node.get("id").asText();

    mockMvc
        .perform(get("/api/session/comparison_session/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.data.groups[0].name").value("Group A"));

    mockMvc
        .perform(
            put("/api/session/comparison_session/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"groups\":[{\"name\":\"Updated\"}]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.groups[0].name").value("Updated"));

    mockMvc.perform(delete("/api/session/comparison_session/" + id)).andExpect(status().isOk());

    mockMvc.perform(get("/api/session/comparison_session/" + id)).andExpect(status().isNotFound());
  }

  @Test
  void virtualStudyGroupsCustomDataAndSettingsWorkLocally() {
    Authentication auth = mock(Authentication.class);
    when(auth.getName()).thenReturn("alice@example.org");

    var vs = controller.saveVirtualStudy(Map.of("name", "My Cohort"), auth).getBody();
    assertNotNull(vs);
    assertEquals(1, controller.listVirtualStudies(auth).getBody().size());

    var cgl =
        controller.saveCustomGeneList(Map.of("genes", List.of("IDH1", "TP53")), auth).getBody();
    assertNotNull(cgl);
    assertEquals(1, controller.listCustomGeneLists(auth).getBody().size());

    controller.createSession("group", Map.of("name", "G1"), auth);
    assertEquals(1, controller.fetchGroups(Map.of(), auth).getBody().size());

    controller.createSession("custom_data", Map.of("studyId", "lgg_ucsf_2014"), auth);
    assertEquals(1, controller.fetchCustomData(Map.of(), auth).getBody().size());

    assertEquals(
        200,
        controller.modifySavedSession("virtual_study", "save", vs.id()).getStatusCode().value());
    assertEquals(
        200,
        controller.modifySavedSession("virtual_study", "delete", vs.id()).getStatusCode().value());
    assertTrue(controller.listVirtualStudies(auth).getBody().isEmpty());

    assertTrue(controller.fetchSettings(Map.of("page", "studyView"), auth).getBody().isEmpty());
    controller.saveSettings(Map.of("page", "studyView", "layout", "grid"), auth);
    assertEquals(
        "grid",
        controller.fetchSettings(Map.of("page", "studyView"), auth).getBody().get("layout"));

    // Retired Heroku URL should also fall back to local mode cleanly
    var herokuFallback =
        new ColumnStoreSessionController(
            "https://cbioportal-session-service.herokuapp.com/session_service/api/sessions/heroku_portal/",
            "",
            "");
    var rec = herokuFallback.createSession("comparison_session", Map.of("k", "v"), null).getBody();
    assertEquals(
        "v", herokuFallback.getSession("comparison_session", rec.id()).getBody().data().get("k"));
  }

  @Test
  void remoteSessionServiceProxyBranchesWorkOverHttp() throws Exception {
    var server =
        com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/sessions/",
        exchange -> {
          String method = exchange.getRequestMethod();
          String path = exchange.getRequestURI().getPath();
          byte[] respBytes;
          int status = 200;
          if ("POST".equals(method) && path.endsWith("query/fetch")) {
            respBytes =
                "[{\"id\":\"r1\",\"type\":\"custom_data\",\"source\":\"u\",\"data\":{}}]"
                    .getBytes();
          } else if ("GET".equals(method) && path.endsWith("/missing")) {
            status = 404;
            respBytes = new byte[0];
          } else if ("POST".equals(method) || "GET".equals(method)) {
            respBytes =
                "{\"id\":\"r1\",\"type\":\"comparison_session\",\"source\":\"u\",\"data\":{\"ok\":true}}"
                    .getBytes();
          } else {
            respBytes = new byte[0];
          }
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, respBytes.length);
          exchange.getResponseBody().write(respBytes);
          exchange.close();
        });
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/sessions";
      var remoteCtrl = new ColumnStoreSessionController(baseUrl, "svcUser", "svcPass");
      assertEquals(
          "r1",
          remoteCtrl.createSession("comparison_session", Map.of("ok", true), null).getBody().id());
      assertEquals("r1", remoteCtrl.getSession("comparison_session", "r1").getBody().id());
      assertEquals(
          404, remoteCtrl.getSession("comparison_session", "missing").getStatusCode().value());
      assertEquals(
          200,
          remoteCtrl
              .updateSession("comparison_session", "r1", Map.of("ok", false), null)
              .getStatusCode()
              .value());
      assertEquals(
          200, remoteCtrl.deleteSession("comparison_session", "r1").getStatusCode().value());
      assertEquals(
          1, remoteCtrl.fetchCustomData(Map.of("studyIds", List.of("s1")), null).getBody().size());
    } finally {
      server.stop(0);
    }
  }
}
