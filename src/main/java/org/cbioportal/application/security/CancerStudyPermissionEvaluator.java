package org.cbioportal.application.security;

import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.Study;
import org.cbioportal.domain.study.StudyStatusRecord;
import org.cbioportal.domain.studyview.StudyViewFilterContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

/**
 * Pure domain + Caffeine-cached PermissionEvaluator for OAuth2 study authorization.
 * Zero org.cbioportal.legacy.* or CacheMapUtil imports.
 */
public class CancerStudyPermissionEvaluator implements PermissionEvaluator {

  private static final Logger log = LoggerFactory.getLogger(CancerStudyPermissionEvaluator.class);

  private static final String ALL_CANCER_STUDIES_ID = "all";
  private static final String ALL_TCGA_CANCER_STUDIES_ID = "all_tcga";
  private static final String ALL_TARGET_CANCER_STUDIES_ID = "all_nci_target";

  private static final String TARGET_TYPE_CANCER_STUDY_ID = "CancerStudyId";
  private static final String TARGET_TYPE_MOLECULAR_PROFILE_ID = "MolecularProfileId";
  private static final String TARGET_TYPE_GENETIC_PROFILE_ID = "GeneticProfileId";
  private static final String TARGET_TYPE_SAMPLE_LIST_ID = "SampleListId";
  private static final String TARGET_TYPE_COLLECTION_OF_SAMPLE_LIST_IDS =
      "Collection<SampleListId>";
  private static final String TARGET_TYPE_COLLECTION_OF_CANCER_STUDY_IDS =
      "Collection<CancerStudyId>";
  private static final String TARGET_TYPE_COLLECTION_OF_MOLECULAR_PROFILE_IDS =
      "Collection<MolecularProfileId>";
  private static final String TARGET_TYPE_COLLECTION_OF_GENETIC_PROFILE_IDS =
      "Collection<GeneticProfileId>";

  private static final String DEFAULT_APP_NAME = "public_portal";
  private static final String PERMISSION_LIST = "LIST";

  private final String appName;
  private final boolean filterGroupsByAppName;
  private final String publicCancerStudiesGroup;
  private final StudySecurityMetadataCache metadataCache;

  public CancerStudyPermissionEvaluator(
      String appName,
      String doFilterGroupsByAppName,
      String alwaysShowCancerStudyGroup,
      StudySecurityMetadataCache metadataCache) {
    this.appName =
        (appName == null || appName.isBlank()) ? DEFAULT_APP_NAME : appName.trim();
    this.filterGroupsByAppName =
        doFilterGroupsByAppName == null || Boolean.parseBoolean(doFilterGroupsByAppName);
    this.publicCancerStudiesGroup =
        (alwaysShowCancerStudyGroup == null || alwaysShowCancerStudyGroup.isBlank())
            ? null
            : alwaysShowCancerStudyGroup.trim();
    this.metadataCache = metadataCache;
  }

  @Override
  public boolean hasPermission(
      Authentication authentication, Object targetDomainObject, Object permission) {
    if (targetDomainObject == null || authentication == null) {
      return false;
    }
    StudyStatusRecord studyStatus = extractStudyStatus(targetDomainObject);
    if (studyStatus == null || authentication.getPrincipal() == null) {
      return false;
    }
    return hasAccessToCancerStudy(authentication, studyStatus, normalizePermission(permission));
  }

  @Override
  public boolean hasPermission(
      Authentication authentication, Serializable targetId, String targetType, Object permission) {
    if (targetId == null || authentication == null) {
      return false;
    }
    String normalizedPerm = normalizePermission(permission);
    try {
      Set<StudyStatusRecord> studies = extractStudiesFromTarget(targetId, targetType);
      if (studies.isEmpty()) {
        return false;
      }
      for (StudyStatusRecord study : studies) {
        if (study == null || !hasAccessToCancerStudy(authentication, study, normalizedPerm)) {
          return false;
        }
      }
      return true;
    } catch (Exception e) {
      log.debug("Permission evaluation failed for targetType={}", targetType, e);
      return false;
    }
  }

  private StudyStatusRecord extractStudyStatus(Object target) {
    return switch (target) {
      case StudyStatusRecord ssr -> ssr;
      case Study study ->
          new StudyStatusRecord(
              study.studyId(), study.publicStudy(), study.groups(), study.status());
      case CancerStudyMetadata csm ->
          new StudyStatusRecord(
              csm.cancerStudyIdentifier(), csm.publicStudy(), csm.groups(), csm.status());
      case MolecularProfile mp -> metadataCache.getStudyStatus(mp.studyId());
      case String studyId -> metadataCache.getStudyStatus(studyId);
      default -> {
        log.debug("Unknown targetDomainObject type: {}", target.getClass().getName());
        yield null;
      }
    };
  }

  private Set<StudyStatusRecord> extractStudiesFromTarget(Object target, String targetType) {
    if (target instanceof StudyViewFilterContext filterContext) {
      return extractStudiesFromIds(
          filterContext.studyIds(), TARGET_TYPE_COLLECTION_OF_CANCER_STUDY_IDS);
    }
    if (target instanceof Collection<?> rawIds) {
      Set<String> stringIds =
          rawIds.stream()
              .filter(Objects::nonNull)
              .map(Object::toString)
              .collect(Collectors.toSet());
      return extractStudiesFromIds(stringIds, targetType);
    }
    if (target instanceof String id) {
      StudyStatusRecord status = extractStudyById(id, targetType);
      return status != null ? Set.of(status) : Set.of();
    }
    return Set.of();
  }

  private StudyStatusRecord extractStudyById(String id, String targetType) {
    return switch (targetType) {
      case TARGET_TYPE_CANCER_STUDY_ID -> metadataCache.getStudyStatus(id);
      case TARGET_TYPE_MOLECULAR_PROFILE_ID, TARGET_TYPE_GENETIC_PROFILE_ID ->
          metadataCache.getStudyStatusByMolecularProfileId(id);
      case TARGET_TYPE_SAMPLE_LIST_ID -> metadataCache.getStudyStatusBySampleListId(id);
      default -> null;
    };
  }

  private Set<StudyStatusRecord> extractStudiesFromIds(Collection<String> ids, String targetType) {
    String singleType =
        switch (targetType) {
          case TARGET_TYPE_COLLECTION_OF_CANCER_STUDY_IDS -> TARGET_TYPE_CANCER_STUDY_ID;
          case TARGET_TYPE_COLLECTION_OF_MOLECULAR_PROFILE_IDS -> TARGET_TYPE_MOLECULAR_PROFILE_ID;
          case TARGET_TYPE_COLLECTION_OF_GENETIC_PROFILE_IDS -> TARGET_TYPE_GENETIC_PROFILE_ID;
          case TARGET_TYPE_COLLECTION_OF_SAMPLE_LIST_IDS -> TARGET_TYPE_SAMPLE_LIST_ID;
          default -> targetType;
        };
    return ids.stream()
        .map(id -> extractStudyById(id, singleType))
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
  }

  private boolean hasAccessToCancerStudy(
      Authentication authentication, StudyStatusRecord study, String permission) {
    if (PERMISSION_LIST.equalsIgnoreCase(permission)) {
      return true;
    }
    if (study.publicStudy()) {
      return true;
    }

    String stableStudyId = study.studyId();
    if (ALL_CANCER_STUDIES_ID.equalsIgnoreCase(stableStudyId)) {
      return true;
    }

    Set<String> grantedAuthorities = getGrantedAuthorities(authentication);
    String upperStudyId = stableStudyId.toUpperCase();

    if (grantedAuthorities.contains(ALL_CANCER_STUDIES_ID.toUpperCase())) {
      return true;
    }
    if (grantedAuthorities.contains(ALL_TCGA_CANCER_STUDIES_ID.toUpperCase())
        && upperStudyId.endsWith("_TCGA")) {
      return true;
    }
    if (grantedAuthorities.contains(ALL_TARGET_CANCER_STUDIES_ID.toUpperCase())
        && (upperStudyId.endsWith("_TARGET")
            || "ALL_TARGET_PHASE1".equals(upperStudyId)
            || "ALL_TARGET_PHASE2".equals(upperStudyId))) {
      return true;
    }
    if (!Collections.disjoint(study.normalizedGroups(), grantedAuthorities)) {
      return true;
    }
    return grantedAuthorities.contains(upperStudyId);
  }

  private Set<String> getGrantedAuthorities(Authentication authentication) {
    String upperAppName = appName.toUpperCase();
    Set<String> rawAuthorities =
        AuthorityUtils.authorityListToSet(authentication.getAuthorities());
    Set<String> granted = new HashSet<>(rawAuthorities.size() + 2);

    String prefix = upperAppName + ":";
    for (String raw : rawAuthorities) {
      String stripped = raw.startsWith("ROLE_") ? raw.substring(5) : raw;
      if (stripped.isEmpty()) {
        continue;
      }
      String upper = stripped.toUpperCase();
      if (filterGroupsByAppName) {
        if (upper.startsWith(prefix)) {
          granted.add(upper.substring(prefix.length()));
        }
      } else {
        granted.add(upper);
      }
    }
    if (publicCancerStudiesGroup != null) {
      granted.add(publicCancerStudiesGroup.toUpperCase());
    }
    return granted;
  }

  private static String normalizePermission(Object permission) {
    return permission == null ? "READ" : permission.toString().toUpperCase();
  }
}