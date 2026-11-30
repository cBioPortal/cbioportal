package org.cbioportal.domain.genomic.cna;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.cbioportal.domain.gene.Gene;

public record DiscreteCnaValue(
    int entrezGeneId,
    int alteration,
    String molecularProfileId,
    String annotationJson,
    String sampleId,
    String patientId,
    String studyId,
    String uniqueSampleKey,
    String uniquePatientKey,
    String driverFilter,
    String driverFilterAnnotation,
    String driverTiersFilter,
    String driverTiersFilterAnnotation,
    Gene gene)
    implements Serializable {

  public static DiscreteCnaValue of(
      int entrezGeneId,
      int alteration,
      String molecularProfileId,
      String annotationJson,
      String sampleId,
      String patientId,
      String studyId,
      String driverFilter,
      String driverFilterAnnotation,
      String driverTiersFilter,
      String driverTiersFilterAnnotation,
      Gene gene) {
    return new DiscreteCnaValue(
        entrezGeneId,
        alteration,
        molecularProfileId,
        annotationJson,
        sampleId,
        patientId,
        studyId,
        StudyTokenUtils.calculateBase64(sampleId, studyId),
        StudyTokenUtils.calculateBase64(patientId, studyId),
        driverFilter,
        driverFilterAnnotation,
        driverTiersFilter,
        driverTiersFilterAnnotation,
        gene);
  }
}
