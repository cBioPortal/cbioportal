package org.cbioportal.application.rest.availability;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class UnavailableStudyIdentifiers {

  private static final long DEFAULT_TTL_MILLIS = 30_000L;
  private static final Logger log = LoggerFactory.getLogger(UnavailableStudyIdentifiers.class);

  private static final String UNAVAILABLE_IDENTIFIERS_SQL =
      """
      SELECT
          cancer_study_identifier AS identifier,
          cancer_study_identifier AS studyId
      FROM cancer_study
      WHERE status != 0
      UNION ALL
      SELECT
          gp.stable_id AS identifier,
          cs.cancer_study_identifier AS studyId
      FROM genetic_profile AS gp
      INNER JOIN cancer_study AS cs ON gp.cancer_study_id = cs.cancer_study_id
      WHERE cs.status != 0
      UNION ALL
      SELECT
          sl.stable_id AS identifier,
          cs.cancer_study_identifier AS studyId
      FROM sample_list AS sl
      INNER JOIN cancer_study AS cs ON sl.cancer_study_id = cs.cancer_study_id
      WHERE cs.status != 0
      SETTINGS use_query_cache = 1
      """;

  private final JdbcClient jdbcClient;
  private final long ttlMillis;
  private final LongSupplier nowMillis;
  private final ReentrantLock refreshLock = new ReentrantLock();

  private volatile Map<String, String> studyIdByIdentifier = Map.of();
  private volatile long nextRefreshMillis = Long.MIN_VALUE;

  @Autowired
  public UnavailableStudyIdentifiers(JdbcClient jdbcClient) {
    this(jdbcClient, DEFAULT_TTL_MILLIS, () -> System.nanoTime() / 1_000_000L);
  }

  UnavailableStudyIdentifiers(JdbcClient jdbcClient, long ttlMillis, LongSupplier nowMillis) {
    this.jdbcClient = jdbcClient;
    this.ttlMillis = ttlMillis;
    this.nowMillis = nowMillis;
  }

  public Map<String, String> get() {
    if (nowMillis.getAsLong() >= nextRefreshMillis && refreshLock.tryLock()) {
      try {
        long now = nowMillis.getAsLong();
        if (now >= nextRefreshMillis) {
          try {
            studyIdByIdentifier = loadUnavailableIdentifiers();
          } catch (RuntimeException e) {
            log.warn("Could not refresh unavailable study identifiers: {}", e.toString());
          }
          nextRefreshMillis = now + ttlMillis;
        }
      } finally {
        refreshLock.unlock();
      }
    }
    return studyIdByIdentifier;
  }

  private Map<String, String> loadUnavailableIdentifiers() {
    Map<String, String> result = new HashMap<>();
    jdbcClient
        .sql(UNAVAILABLE_IDENTIFIERS_SQL)
        .query(
            (rs, rowNum) -> {
              String identifier = rs.getString(1); // 1: identifier
              String studyId = rs.getString(2); // 2: studyId
              if (identifier != null && studyId != null) {
                result.put(identifier, studyId);
              }
              return null;
            })
        .list();
    return Map.copyOf(result);
  }
}
