package org.cbioportal.domain.genomic.cna;

import java.io.Serializable;
import java.util.List;
import org.cbioportal.domain.gene.Gene;

public record GisticPeak(
    int gisticRoiId,
    String studyId,
    int chromosome,
    String cytoband,
    long widePeakStart,
    long widePeakEnd,
    double qValue,
    boolean amp,
    List<Gene> genes)
    implements Serializable {

  public GisticPeak withGenes(List<Gene> attachedGenes) {
    return new GisticPeak(
        gisticRoiId,
        studyId,
        chromosome,
        cytoband,
        widePeakStart,
        widePeakEnd,
        qValue,
        amp,
        attachedGenes == null ? List.of() : List.copyOf(attachedGenes));
  }
}
