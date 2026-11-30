package org.cbioportal.application.rest.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class JsonAnnotationMapperUtil {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private JsonAnnotationMapperUtil() {}

  public static Map<String, Object> parseFlatJsonObject(String annotationJson) {
    if (annotationJson == null || annotationJson.isBlank()) {
      return null;
    }
    try {
      JsonNode root = OBJECT_MAPPER.readTree(annotationJson);
      if (root == null || !root.isObject()) {
        return null;
      }
      return toMap(root);
    } catch (Exception e) {
      throw new IllegalArgumentException("Failed to parse annotation JSON for namespaceColumns", e);
    }
  }

  public static Map<String, Map<String, Object>> parseNestedNamespaceMap(String annotationJson) {
    if (annotationJson == null || annotationJson.isBlank()) {
      return null;
    }
    try {
      JsonNode root = OBJECT_MAPPER.readTree(annotationJson);
      if (root == null || !root.isObject()) {
        return null;
      }
      Map<String, Map<String, Object>> outer = new LinkedHashMap<>();
      var fields = root.fields();
      while (fields.hasNext()) {
        var entry = fields.next();
        if (entry.getValue() != null && entry.getValue().isObject()) {
          outer.put(entry.getKey(), toMap(entry.getValue()));
        }
      }
      return Collections.unmodifiableMap(outer);
    } catch (Exception e) {
      throw new IllegalArgumentException(
          "Failed to parse nested annotation JSON for namespaceColumns", e);
    }
  }

  private static Map<String, Object> toMap(JsonNode objectNode) {
    Map<String, Object> map = new LinkedHashMap<>();
    var fields = objectNode.fields();
    while (fields.hasNext()) {
      var entry = fields.next();
      JsonNode val = entry.getValue();
      if (val == null || val.isNull()) {
        map.put(entry.getKey(), null);
      } else if (val.isBoolean()) {
        map.put(entry.getKey(), val.booleanValue());
      } else if (val.isIntegralNumber()) {
        map.put(entry.getKey(), val.canConvertToInt() ? val.intValue() : val.longValue());
      } else if (val.isFloatingPointNumber()) {
        map.put(entry.getKey(), val.doubleValue());
      } else if (val.isTextual()) {
        map.put(entry.getKey(), val.textValue());
      } else if (val.isObject()) {
        map.put(entry.getKey(), toMap(val));
      } else {
        map.put(entry.getKey(), val.toString());
      }
    }
    return Collections.unmodifiableMap(map);
  }
}
