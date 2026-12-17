/*
 * Copyright (c) 2017-2026 Memorial Sloan-Kettering Cancer Center.
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cbioportal.legacy.web;

import org.cbioportal.legacy.utils.config.annotation.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/**
 * Enforces study-level READ authorization for {@link MskEntityTranslationController}, where the
 * target {@code studyId} is resolved dynamically from {@code sampleID} rather than passed as a
 * request parameter.
 */
@Service
@ConditionalOnProperty(name = "msk_entity_translation_enabled", havingValue = "true")
public class MskEntityTranslationAuthorizationService {

  @PreAuthorize(
      "hasPermission(#studyId, 'CancerStudyId', T(org.cbioportal.legacy.utils.security.AccessLevel).READ)")
  public void checkReadAccess(String studyId) {
    // Authorization enforced by @PreAuthorize
  }
}
