package org.cbioportal.domain.common;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic Base64 composite key utility for (entityId, studyId) pairs. Replaces legacy Encoder
 * and UniqueKeyExtractor without reflection or intermediate buffers.
 */
public final class StudyTokenUtils {

  private static final char DELIMITER = ':';

  private StudyTokenUtils() {}

  public static String calculateBase64(String entityId, String studyId) {
    if (entityId == null || studyId == null) {
      return null;
    }
    String raw = entityId + DELIMITER + studyId;
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  public static DecodedUniqueKey decodeBase64Key(String uniqueKey) {
    if (uniqueKey == null || uniqueKey.isBlank()) {
      throw new IllegalArgumentException("Unique key must not be null or blank");
    }
    byte[] decodedBytes = Base64.getDecoder().decode(uniqueKey);
    String decoded = new String(decodedBytes, StandardCharsets.UTF_8);
    int separatorIdx = decoded.indexOf(DELIMITER);
    if (separatorIdx <= 0 || separatorIdx == decoded.length() - 1) {
      throw new IllegalArgumentException("Malformed unique key: " + uniqueKey);
    }
    return new DecodedUniqueKey(
        decoded.substring(0, separatorIdx), decoded.substring(separatorIdx + 1));
  }

  public static List<String> extractUniqueStudyIds(Collection<String> uniqueKeys) {
    if (uniqueKeys == null || uniqueKeys.isEmpty()) {
      return List.of();
    }
    return uniqueKeys.stream()
        .filter(Objects::nonNull)
        .map(key -> decodeBase64Key(key).studyId())
        .distinct()
        .toList();
  }

  public record DecodedUniqueKey(String entityId, String studyId) {}
}
