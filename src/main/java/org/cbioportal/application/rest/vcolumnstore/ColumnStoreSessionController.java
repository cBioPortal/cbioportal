package org.cbioportal.application.rest.vcolumnstore;

import io.swagger.v3.oas.annotations.Hidden;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * Handles UI session endpoints ({@code /api/session/**}) used by Group Comparison, Virtual Studies,
 * Custom Groups, Custom Gene Lists, and Page Settings. Delegates to an external {@code
 * session-service} when {@code session.service.url} is configured with a live HTTP(S) endpoint, and
 * otherwise stores sessions in a bounded in-memory LRU map.
 */
@Hidden
@RestController
@RequestMapping("/api/session")
public class ColumnStoreSessionController {

  private static final int MAX_LOCAL_SESSIONS = 10_000;
  private static final String RETIRED_HEROKU_HOST = "cbioportal-session-service.herokuapp.com";

  public record SessionRecord(String id, String type, String source, Map<String, Object> data) {}

  private final Map<String, SessionRecord> localStore =
      Collections.synchronizedMap(
          new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, SessionRecord> eldest) {
              return size() > MAX_LOCAL_SESSIONS;
            }
          });

  private final Map<String, Map<String, Object>> localSettingsByUserAndPage =
      Collections.synchronizedMap(new LinkedHashMap<>());

  private final String remoteBaseUrl;
  private final RestClient restClient;

  public ColumnStoreSessionController(
      @Value("${session.service.url:}") String sessionServiceUrl,
      @Value("${session.service.user:}") String sessionServiceUser,
      @Value("${session.service.password:}") String sessionServicePassword) {
    String trimmed = sessionServiceUrl == null ? "" : sessionServiceUrl.trim();
    if (isRemoteHttpUrl(trimmed)) {
      this.remoteBaseUrl = trimmed.endsWith("/") ? trimmed : (trimmed + "/");
      RestClient.Builder builder = RestClient.builder().baseUrl(this.remoteBaseUrl);
      if (sessionServiceUser != null
          && !sessionServiceUser.isBlank()
          && sessionServicePassword != null) {
        builder.defaultHeaders(h -> h.setBasicAuth(sessionServiceUser, sessionServicePassword));
      }
      this.restClient = builder.build();
    } else {
      this.remoteBaseUrl = null;
      this.restClient = null;
    }
  }

  private static boolean isRemoteHttpUrl(String url) {
    if (url.isEmpty() || url.contains(RETIRED_HEROKU_HOST)) {
      return false;
    }
    return url.startsWith("http://") || url.startsWith("https://");
  }

  private static String storeKey(String type, String id) {
    return type + ":" + id;
  }

  private static String resolveSource(Authentication authentication) {
    if (authentication != null
        && authentication.getName() != null
        && !authentication.getName().isBlank()) {
      return authentication.getName();
    }
    return "anonymousUser";
  }

  @PostMapping(
      value = "/{type}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SessionRecord> createSession(
      @PathVariable String type,
      @RequestBody(required = false) Map<String, Object> body,
      Authentication authentication) {
    Map<String, Object> payload = body != null ? body : Map.of();
    String source = resolveSource(authentication);
    if (restClient != null) {
      Map<String, Object> remoteReq = new LinkedHashMap<>();
      remoteReq.put("source", source);
      remoteReq.put("data", payload);
      SessionRecord created =
          restClient
              .post()
              .uri("{type}", type)
              .contentType(MediaType.APPLICATION_JSON)
              .body(remoteReq)
              .retrieve()
              .body(SessionRecord.class);
      return ResponseEntity.ok(created);
    }
    String id = UUID.randomUUID().toString();
    SessionRecord record = new SessionRecord(id, type, source, payload);
    localStore.put(storeKey(type, id), record);
    return ResponseEntity.ok(record);
  }

  @GetMapping(value = "/{type}/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SessionRecord> getSession(
      @PathVariable String type, @PathVariable String id) {
    if (restClient != null) {
      try {
        SessionRecord found =
            restClient.get().uri("{type}/{id}", type, id).retrieve().body(SessionRecord.class);
        return found != null ? ResponseEntity.ok(found) : ResponseEntity.notFound().build();
      } catch (Exception e) {
        return ResponseEntity.notFound().build();
      }
    }
    SessionRecord found = localStore.get(storeKey(type, id));
    if (found == null) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(found);
  }

  @PutMapping(
      value = "/{type}/{id}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SessionRecord> updateSession(
      @PathVariable String type,
      @PathVariable String id,
      @RequestBody(required = false) Map<String, Object> body,
      Authentication authentication) {
    Map<String, Object> payload = body != null ? body : Map.of();
    String source = resolveSource(authentication);
    if (restClient != null) {
      Map<String, Object> remoteReq = new LinkedHashMap<>();
      remoteReq.put("source", source);
      remoteReq.put("data", payload);
      restClient
          .put()
          .uri("{type}/{id}", type, id)
          .contentType(MediaType.APPLICATION_JSON)
          .body(remoteReq)
          .retrieve()
          .toBodilessEntity();
      return ResponseEntity.ok(new SessionRecord(id, type, source, payload));
    }
    SessionRecord updated = new SessionRecord(id, type, source, payload);
    localStore.put(storeKey(type, id), updated);
    return ResponseEntity.ok(updated);
  }

  @DeleteMapping(value = "/{type}/{id}")
  public ResponseEntity<Void> deleteSession(@PathVariable String type, @PathVariable String id) {
    if (restClient != null) {
      restClient.delete().uri("{type}/{id}", type, id).retrieve().toBodilessEntity();
      return ResponseEntity.ok().build();
    }
    localStore.remove(storeKey(type, id));
    return ResponseEntity.ok().build();
  }

  @PostMapping(
      value = "/virtual_study/save",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SessionRecord> saveVirtualStudy(
      @RequestBody(required = false) Map<String, Object> body, Authentication authentication) {
    return createSession("virtual_study", body, authentication);
  }

  @PostMapping(
      value = "/custom_gene_list/save",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<SessionRecord> saveCustomGeneList(
      @RequestBody(required = false) Map<String, Object> body, Authentication authentication) {
    return createSession("custom_gene_list", body, authentication);
  }

  @GetMapping(
      value =
          "/{type:virtual_study|group|custom_data|custom_gene_list}/{operation:save|delete}/{id}")
  public ResponseEntity<Void> modifySavedSession(
      @PathVariable String type, @PathVariable String operation, @PathVariable String id) {
    if ("delete".equalsIgnoreCase(operation) && restClient == null) {
      localStore.remove(storeKey(type, id));
    }
    return new ResponseEntity<>(HttpStatus.OK);
  }

  @GetMapping(value = "/virtual_study", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<SessionRecord>> listVirtualStudies(Authentication authentication) {
    return ResponseEntity.ok(
        listLocalByTypeAndUser("virtual_study", resolveSource(authentication)));
  }

  @GetMapping(value = "/custom_gene_list", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<SessionRecord>> listCustomGeneLists(Authentication authentication) {
    return ResponseEntity.ok(
        listLocalByTypeAndUser("custom_gene_list", resolveSource(authentication)));
  }

  @PostMapping(
      value = "/groups/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<SessionRecord>> fetchGroups(
      @RequestBody(required = false) Map<String, Object> filter, Authentication authentication) {
    return ResponseEntity.ok(listLocalByTypeAndUser("group", resolveSource(authentication)));
  }

  @PostMapping(
      value = "/custom_data/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<SessionRecord>> fetchCustomData(
      @RequestBody(required = false) Map<String, Object> filter, Authentication authentication) {
    if (restClient != null && filter != null) {
      try {
        List<SessionRecord> list =
            restClient
                .post()
                .uri("custom_data/query/fetch")
                .contentType(MediaType.APPLICATION_JSON)
                .body(filter)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return ResponseEntity.ok(list != null ? list : List.of());
      } catch (Exception e) {
        return ResponseEntity.ok(List.of());
      }
    }
    return ResponseEntity.ok(listLocalByTypeAndUser("custom_data", resolveSource(authentication)));
  }

  @PostMapping(value = "/settings", consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> saveSettings(
      @RequestBody(required = false) Map<String, Object> body, Authentication authentication) {
    if (body != null) {
      String page = Objects.toString(body.get("page"), "default");
      String key = resolveSource(authentication) + ":" + page;
      localSettingsByUserAndPage.put(key, body);
    }
    return ResponseEntity.ok().build();
  }

  @PostMapping(
      value = "/settings/fetch",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Map<String, Object>> fetchSettings(
      @RequestBody(required = false) Map<String, Object> body, Authentication authentication) {
    String page = body != null ? Objects.toString(body.get("page"), "default") : "default";
    String key = resolveSource(authentication) + ":" + page;
    Map<String, Object> saved = localSettingsByUserAndPage.get(key);
    return ResponseEntity.ok(saved != null ? saved : Collections.emptyMap());
  }

  private List<SessionRecord> listLocalByTypeAndUser(String type, String source) {
    List<SessionRecord> matches = new ArrayList<>();
    synchronized (localStore) {
      for (SessionRecord rec : localStore.values()) {
        if (type.equals(rec.type()) && Objects.equals(source, rec.source())) {
          matches.add(rec);
        }
      }
    }
    return matches;
  }
}
