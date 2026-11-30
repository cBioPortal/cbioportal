package org.cbioportal.application.file.export;

import java.io.BufferedOutputStream;
import org.cbioportal.application.file.export.exporters.ExportDetails;
import org.cbioportal.application.file.export.services.ExportService;
import org.cbioportal.application.file.export.services.ZipOutputStreamWriterService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@ConditionalOnProperty(name = "feature.study.export", havingValue = "true")
public class ExportController {

  private final ExportService exportService;

  public ExportController(ExportService exportService) {
    this.exportService = exportService;
  }

  @PreAuthorize("hasPermission(#studyId, 'CancerStudyId', 'READ')")
  @GetMapping("/export/study/{studyId}.zip")
  public ResponseEntity<StreamingResponseBody> downloadStudyData(@PathVariable String studyId) {
    if (!exportService.isStudyExportable(studyId)) {
      return ResponseEntity.notFound().build();
    }

    return ResponseEntity.ok()
        .contentType(new MediaType("application", "zip"))
        .header("Content-Disposition", "attachment; filename=\"" + studyId + ".zip\"")
        .body(
            outputStream -> {
              try (BufferedOutputStream bos = new BufferedOutputStream(outputStream);
                  ZipOutputStreamWriterService zipFactory = new ZipOutputStreamWriterService(bos)) {
                exportService.exportData(zipFactory, new ExportDetails(studyId));
              }
            });
  }
}
