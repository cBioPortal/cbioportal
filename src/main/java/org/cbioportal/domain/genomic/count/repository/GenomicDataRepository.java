package org.cbioportal.domain.genomic.count.repository;

import java.util.List;
import java.util.Map;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.genomic.count.GenomicDataCount;
import org.cbioportal.domain.genomic.count.GenomicDataCountItem;
import org.cbioportal.domain.studyview.GenomicDataBinFilter;
import org.cbioportal.domain.studyview.GenomicDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface GenomicDataRepository {

  List<GenomicDataCount> getMolecularProfileSampleCounts(
      StudyViewFilterContext studyViewFilterContext);

  List<ClinicalDataCount> getGenomicDataBinCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataBinFilter> genomicDataBinFilters);

  List<GenomicDataCountItem> getCNACounts(
      StudyViewFilterContext studyViewFilterContext, List<GenomicDataFilter> genomicDataFilters);

  Map<String, Integer> getMutationCounts(
      StudyViewFilterContext studyViewFilterContext, GenomicDataFilter mutationFilter);

  List<GenomicDataCountItem> getMutationCountsByType(
      StudyViewFilterContext studyViewFilterContext,
      List<GenomicDataFilter> genomicDataFilters,
      boolean includeSampleIds,
      String hugoGeneSymbol);
}
