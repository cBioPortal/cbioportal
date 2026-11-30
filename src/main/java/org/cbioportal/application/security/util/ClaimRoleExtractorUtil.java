package org.cbioportal.application.security.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClaimRoleExtractorUtil {

  private static final Logger log = LoggerFactory.getLogger(ClaimRoleExtractorUtil.class);
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private ClaimRoleExtractorUtil() {}

  public static Collection<String> extractClientRoles(
      final Map<String, Object> claims, final String jwtRolesPath) {
    if (claims == null || claims.isEmpty() || jwtRolesPath == null || jwtRolesPath.isBlank()) {
      return List.of();
    }
    Object cursor = claims;
    for (String keyName : jwtRolesPath.split("::")) {
      if (cursor instanceof Map<?, ?> mapCursor && mapCursor.containsKey(keyName)) {
        cursor = mapCursor.get(keyName);
      } else {
        return List.of();
      }
    }

    if (cursor instanceof Collection<?> collection) {
      Set<String> roles = new LinkedHashSet<>(collection.size());
      for (Object item : collection) {
        if (item != null) {
          roles.add(item.toString());
        }
      }
      return roles;
    }

    if (cursor instanceof String textValue) {
      return extractRolesFromJsonText(textValue);
    }

    return List.of();
  }

  public static Collection<String> extractClientRoles(
      final String claimsJson, final String jwtRolesPath) {
    try {
      JsonNode root = OBJECT_MAPPER.readTree(claimsJson);
      return extractClientRoles(root, jwtRolesPath);
    } catch (Exception e) {
      log.debug("Failed to parse JWT claims JSON string", e);
      return List.of();
    }
  }

  public static Collection<String> extractClientRoles(
      final JsonNode claims, final String jwtRolesPath) {
    if (claims == null || jwtRolesPath == null || jwtRolesPath.isBlank()) {
      return List.of();
    }
    try {
      JsonNode rolesCursor = claims;
      for (String keyName : jwtRolesPath.split("::")) {
        if (rolesCursor.has(keyName)) {
          rolesCursor = rolesCursor.get(keyName);
        } else {
          return List.of();
        }
      }
      if (rolesCursor.isTextual()) {
        rolesCursor = OBJECT_MAPPER.readTree(rolesCursor.asText());
      }
      return StreamSupport.stream(rolesCursor.spliterator(), false)
          .map(JsonNode::asText)
          .collect(Collectors.toSet());
    } catch (Exception e) {
      log.debug("Could not extract roles along path {}", jwtRolesPath, e);
      return List.of();
    }
  }

  private static Collection<String> extractRolesFromJsonText(String jsonText) {
    try {
      JsonNode node = OBJECT_MAPPER.readTree(jsonText);
      if (node.isArray()) {
        return StreamSupport.stream(node.spliterator(), false)
            .map(JsonNode::asText)
            .collect(Collectors.toSet());
      }
    } catch (Exception e) {
      log.debug("Failed to parse textual role array", e);
    }
    return List.of();
  }
}
