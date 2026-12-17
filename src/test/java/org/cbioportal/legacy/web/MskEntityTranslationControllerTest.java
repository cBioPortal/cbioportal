/*
 * Copyright (c) 2017-2026 Memorial Sloan-Kettering Cancer Center.
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cbioportal.legacy.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import org.cbioportal.legacy.service.PatientService;
import org.cbioportal.legacy.service.SampleService;
import org.cbioportal.legacy.service.exception.SampleNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ModelMap;

@ExtendWith(MockitoExtension.class)
class MskEntityTranslationControllerTest {

  @Mock private SampleService sampleService;
  @Mock private PatientService patientService;
  @Mock private MskEntityTranslationAuthorizationService authorizationService;

  @InjectMocks private MskEntityTranslationController controller;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(
        controller,
        "sampleViewURL",
        "https://example.org/case?study_id=STUDY_ID&sample_id=SAMPLE_ID");
  }

  @Test
  void redirectImpactChecksReadAccessBeforeLookup() throws Exception {
    String sampleId = "P-0001234-T01-IM6";
    controller.redirectIMPACT(sampleId, new ModelMap());
    verify(authorizationService).checkReadAccess("mskimpact");
    verify(sampleService).getSampleInStudy("mskimpact", sampleId);
  }

  @Test
  void existsDeniesAccessWhenUnauthorized() {
    String sampleId = "P-0001234-T01-AS1";
    doThrow(new AccessDeniedException("Denied"))
        .when(authorizationService)
        .checkReadAccess("mskarcher");

    assertThrows(AccessDeniedException.class, () -> controller.exists(sampleId, new ModelMap()));
    verifyNoInteractions(sampleService, patientService);
  }

  @Test
  void existsReturnsTrueWhenAuthorizedAndSamplePresent() {
    String sampleId = "P-0001234-T01-TS1";
    HashMap<String, Boolean> result = controller.exists(sampleId, new ModelMap());
    verify(authorizationService).checkReadAccess("mskraindance");
    assertEquals(Boolean.TRUE, result.get("exists"));
  }

  @Test
  void redirectImpactDeniesAccessWhenUnauthorized() {
    String sampleId = "P-0001234-T01-IM6";
    doThrow(new AccessDeniedException("Denied"))
        .when(authorizationService)
        .checkReadAccess("mskimpact");

    assertThrows(
        AccessDeniedException.class, () -> controller.redirectIMPACT(sampleId, new ModelMap()));
    verifyNoInteractions(sampleService, patientService);
  }

  @Test
  void redirectCrdbAndDarwinCheckReadAccess() {
    String sampleId = "P-0001234-T01-IM6";
    controller.redirectCRDB(sampleId, new ModelMap());
    controller.redirectDarwin(sampleId, new ModelMap());
    verify(authorizationService, org.mockito.Mockito.times(2)).checkReadAccess("mskimpact");
  }

  @Test
  void existsReturnsFalseWhenAuthorizedAndSampleMissing() throws Exception {
    String sampleId = "P-0001234-T01-IM6";
    when(sampleService.getSampleInStudy("mskimpact", sampleId))
        .thenThrow(new SampleNotFoundException("mskimpact", sampleId));

    HashMap<String, Boolean> result = controller.exists(sampleId, new ModelMap());
    verify(authorizationService).checkReadAccess("mskimpact");
    assertEquals(Boolean.FALSE, result.get("exists"));
  }

  @Test
  void existsDeniesAccessWhenArcherFallbackToImpactIsUnauthorized() throws Exception {
    String sampleId = "P-0001234-T01-AS1";
    when(sampleService.getSampleInStudy("mskarcher", sampleId))
        .thenThrow(new SampleNotFoundException("mskarcher", sampleId));
    doNothing().when(authorizationService).checkReadAccess("mskarcher");
    doThrow(new AccessDeniedException("Denied"))
        .when(authorizationService)
        .checkReadAccess("mskimpact");

    assertThrows(AccessDeniedException.class, () -> controller.exists(sampleId, new ModelMap()));
    verifyNoInteractions(patientService);
  }
}
