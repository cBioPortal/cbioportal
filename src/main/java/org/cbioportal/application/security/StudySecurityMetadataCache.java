package org.cbioportal.application.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.cbioportal.domain.profile.repository.MolecularProfileRepository;
import org.cbioportal.domain.study.StudyStatusRecord;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Bounded in-process 60-second TTL Caffeine cache for study permission metadata. Replaces legacy
 * CacheMapUtil and distributed caches (Invariant 9 & 10).
 */
@Component
public class StudySecurityMetadataCache {

  private static final String CACHE_KEY_STUDIES = "ALL_STUDY_STATUSES";
  private static final String CACHE_KEY_PROFILES = "ALL_PROFILE_STUDY_MAP";
  private static final String CACHE_KEY_SAMPLE_LISTS = "ALL_SAMPLE_LIST_STUDY_MAP";

  private final StudyRepository studyRepository;
  private final MolecularProfileRepository molecularProfileRepository;
  private final JdbcClient jdbcClient;

  private final Cache<String, Map<String, StudyStatusRecord>> studyStatusCache =
      Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(60)).maximumSize(1).build();

  private final Cache<String, Map<String, String>> lookupMapCache =
      Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(60)).maximumSize(4).build();

  public StudySecurityMetadataCache(
      StudyRepository studyRepository,
      MolecularProfileRepository molecularProfileRepository,
      JdbcClient jdbcClient) {
    this.studyRepository = studyRepository;
    this.molecularProfileRepository = molecularProfileRepository;
    this.jdbcClient = jdbcClient;
  }

  public StudyStatusRecord getStudyStatus(String studyId) {
    if (studyId == null) {
      return null;
    }
    Map<String, StudyStatusRecord> allStudies =
        studyStatusCache.get(CACHE_KEY_STUDIES, k -> studyRepository.getAllStudyStatuses());
    return allStudies != null ? allStudies.get(studyId) : null;
  }

  public StudyStatusRecord getStudyStatusByMolecularProfileId(String molecularProfileId) {
    if (molecularProfileId == null) {
      return null;
    }
    Map<String, String> profileToStudy =
        lookupMapCache.get(
            CACHE_KEY_PROFILES,
            k -> molecularProfileRepository.getAllMolecularProfileIdToStudyIdMap());
    String studyId = profileToStudy != null ? profileToStudy.get(molecularProfileId) : null;
    return studyId != null ? getStudyStatus(studyId) : null;
  }

  public StudyStatusRecord getStudyStatusBySampleListId(String sampleListId) {
    if (sampleListId == null) {
      return null;
    }
    Map<String, String> sampleListToStudy =
        lookupMapCache.get(CACHE_KEY_SAMPLE_LISTS, k -> loadSampleListToStudyIdMap());
    String studyId = sampleListToStudy != null ? sampleListToStudy.get(sampleListId) : null;
    return studyId != null ? getStudyStatus(studyId) : null;
  }

  public String getStudyIdBySampleListId(String sampleListId) {
    StudyStatusRecord status = getStudyStatusBySampleListId(sampleListId);
    return status != null ? status.studyId() : null;
  }

  public void invalidateAll() {
    studyStatusCache.invalidateAll();
    lookupMapCache.invalidateAll();
  }

  private Map<String, String> loadSampleListToStudyIdMap() {
    String sql =
        """
        SELECT
            sample_list.stable_id,
            cancer_study.cancer_study_identifier
        FROM sample_list
        INNER JOIN cancer_study ON sample_list.cancer_study_id = cancer_study.cancer_study_id
        SETTINGS use_query_cache = 1
        """;
    Map<String, String> map = new LinkedHashMap<>();
    jdbcClient
        .sql(sql)
        .query(
            (rs, rowNum) -> {
              map.put(rs.getString(1), rs.getString(2)); // 1: stable_id, 2: cancer_study_identifier
              return null;
            })
        .list();
    return Map.copyOf(map);
  }
}
