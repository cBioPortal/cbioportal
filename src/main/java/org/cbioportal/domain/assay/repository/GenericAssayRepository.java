package org.cbioportal.domain.assay.repository;

import java.util.List;
import org.cbioportal.domain.assay.GenericAssayDataCountItem;
import org.cbioportal.domain.assay.GenericAssayMeta;
import org.cbioportal.domain.clinical.ClinicalDataCount;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.studyview.GenericAssayDataBinFilter;
import org.cbioportal.domain.studyview.GenericAssayDataFilter;
import org.cbioportal.domain.studyview.StudyViewFilterContext;

public interface GenericAssayRepository {

  List<MolecularProfile> getGenericAssayProfiles();

  List<MolecularProfile> getFilteredMolecularProfilesByAlterationType(
      StudyViewFilterContext studyViewFilterContext, String alterationType);

  List<ClinicalDataCount> getGenericAssayDataBinCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataBinFilter> genericAssayDataBinFilters);

  List<GenericAssayDataCountItem> getGenericAssayDataCounts(
      StudyViewFilterContext studyViewFilterContext,
      List<GenericAssayDataFilter> genericAssayDataFilters);

  List<GenericAssayDataCountItem> getGenericAssayDataCountsByProfileType(
      StudyViewFilterContext studyViewFilterContext, String profileType);

  List<String> getGenericAssayStableIdsByProfileIds(List<String> molecularProfileIds);

  List<GenericAssayMeta> getGenericAssayMetaByStableIds(
      List<String> stableIds, String searchTerm, Integer pageSize, Integer offset);

  int countGenericAssayMetaByStableIds(List<String> stableIds, String searchTerm);

  List<GenericAssayMeta> getGenericAssayMetaByProfileIds(
      List<String> profileIds,
      List<String> stableIds,
      String searchTerm,
      Integer pageSize,
      Integer offset);

  int countGenericAssayMetaByProfileIds(
      List<String> profileIds, List<String> stableIds, String searchTerm);
}
