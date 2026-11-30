package org.cbioportal.application.seo;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.cbioportal.domain.cohort.Patient;
import org.cbioportal.domain.cohort.repository.PatientRepository;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.common.SortAndSearchCriteria;
import org.cbioportal.domain.study.CancerStudyMetadata;
import org.cbioportal.domain.study.repository.StudyRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
public class SitemapController {

  private static final int MAX_URLS_PER_SITEMAP = 50_000;
  private static final int PATIENTS_PER_PAGE = MAX_URLS_PER_SITEMAP - 1;

  private final SitemapFeature sitemapFeature;
  private final StudyRepository studyRepository;
  private final PatientRepository patientRepository;

  public SitemapController(
      SitemapFeature sitemapFeature,
      StudyRepository studyRepository,
      PatientRepository patientRepository) {
    this.sitemapFeature = sitemapFeature;
    this.studyRepository = studyRepository;
    this.patientRepository = patientRepository;
  }

  @GetMapping(value = "/sitemap_index.xml", produces = MediaType.APPLICATION_XML_VALUE)
  public ResponseEntity<String> sitemapIndex(HttpServletRequest request) {
    if (!sitemapFeature.isEnabled()) {
      return ResponseEntity.notFound().build();
    }

    String baseUrl = SeoRequestUtil.resolveBaseUrl(request);

    List<CancerStudyMetadata> publicStudies =
        studyRepository.getCancerStudiesMetadataSummary(SortAndSearchCriteria.NONE).stream()
            .filter(CancerStudyMetadata::publicStudy)
            .toList();

    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<sitemapindex xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
    for (CancerStudyMetadata study : publicStudies) {
      String studyId = study.cancerStudyIdentifier();
      int pageCount = pageCountForStudy(study);
      for (int page = 0; page != pageCount; page++) {
        String loc = baseUrl + "/sitemap_study.xml?studyId=" + urlEncode(studyId) + "&page=" + page;
        xml.append("  <sitemap>\n    <loc>")
            .append(xmlEscape(loc))
            .append("</loc>\n  </sitemap>\n");
      }
    }
    xml.append("</sitemapindex>\n");

    return xmlResponse(xml.toString());
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @GetMapping(value = "/sitemap_study.xml", produces = MediaType.APPLICATION_XML_VALUE)
  public ResponseEntity<String> sitemapStudy(
      HttpServletRequest request,
      @RequestParam String studyId,
      @RequestParam(defaultValue = "0") int page) {
    if (!sitemapFeature.isEnabled() || page < 0) {
      return ResponseEntity.notFound().build();
    }
    if (!studyRepository.existsByStudyId(studyId)) {
      return ResponseEntity.notFound().build();
    }

    String baseUrl = SeoRequestUtil.resolveBaseUrl(request);

    List<Patient> patients =
        patientRepository.getPatients(
            List.of(studyId),
            null,
            null,
            ProjectionType.ID,
            PATIENTS_PER_PAGE,
            page,
            "patientId",
            "ASC");

    if (page > 0 && patients.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
    if (page == 0) {
      appendUrl(xml, baseUrl + "/study/summary?id=" + urlEncode(studyId));
    }
    for (Patient patient : patients) {
      appendUrl(
          xml,
          baseUrl
              + "/patient?studyId="
              + urlEncode(studyId)
              + "&caseId="
              + urlEncode(patient.patientId()));
    }
    xml.append("</urlset>\n");

    return xmlResponse(xml.toString());
  }

  private int pageCountForStudy(CancerStudyMetadata study) {
    int sampleCount = study.allSampleCount();
    if (sampleCount > 0 && sampleCount <= PATIENTS_PER_PAGE) {
      return 1;
    }
    int patientCount =
        (int)
            patientRepository
                .getMetaPatients(List.of(study.cancerStudyIdentifier()), null, null)
                .totalCount();
    return Math.max(1, ceilDiv(patientCount, PATIENTS_PER_PAGE));
  }

  private static void appendUrl(StringBuilder xml, String loc) {
    xml.append("  <url>\n    <loc>").append(xmlEscape(loc)).append("</loc>\n  </url>\n");
  }

  private ResponseEntity<String> xmlResponse(String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_XML);
    headers.add("X-Robots-Tag", "noindex");
    return new ResponseEntity<>(body, headers, HttpStatus.OK);
  }

  private static int ceilDiv(int a, int b) {
    return (a + b - 1) / b;
  }

  private static String urlEncode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private static String xmlEscape(String value) {
    return value
        .replace("&", "&amp;")
        .replace(String.valueOf((char) 60), "&lt;")
        .replace(String.valueOf((char) 62), "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;");
  }
}
