package org.cbioportal.domain.genomic.sv;

import java.io.Serializable;
import org.cbioportal.domain.common.StudyTokenUtils;

public record StructuralVariant(
    String molecularProfileId,
    String sampleId,
    String patientId,
    String studyId,
    String uniqueSampleKey,
    String uniquePatientKey,
    Integer site1EntrezGeneId,
    String site1HugoSymbol,
    String site1EnsemblTranscriptId,
    String site1Contig,
    String site1Region,
    Integer site1RegionNumber,
    String site1Chromosome,
    Long site1Position,
    String site1Description,
    Integer site2EntrezGeneId,
    String site2HugoSymbol,
    String site2EnsemblTranscriptId,
    String site2Contig,
    String site2Region,
    Integer site2RegionNumber,
    String site2Chromosome,
    Long site2Position,
    String site2Description,
    String site2EffectOnFrame,
    String ncbiBuild,
    Boolean dnaSupport,
    Boolean rnaSupport,
    Integer normalReadCount,
    Integer tumorReadCount,
    Integer normalVariantCount,
    Integer tumorVariantCount,
    Integer normalPairedEndReadCount,
    Integer tumorPairedEndReadCount,
    Integer normalSplitReadCount,
    Integer tumorSplitReadCount,
    String annotation,
    String breakpointType,
    String connectionType,
    String eventInfo,
    String variantClass,
    Long length,
    String comments,
    String svStatus,
    String annotationJson,
    String driverFilter,
    String driverFilterAnnotation,
    String driverTiersFilter,
    String driverTiersFilterAnnotation)
    implements Serializable {

  public static String sampleKey(String sampleId, String studyId) {
    return StudyTokenUtils.calculateBase64(sampleId, studyId);
  }

  public static String patientKey(String patientId, String studyId) {
    return StudyTokenUtils.calculateBase64(patientId, studyId);
  }
}
