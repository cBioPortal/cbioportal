package org.cbioportal.domain.clinical.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.clinical.ClinicalAttribute;
import org.cbioportal.domain.clinical.ClinicalAttributeCount;
import org.cbioportal.domain.clinical.ClinicalDataType;
import org.cbioportal.domain.cohort.SampleIdentifier;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;

public interface ClinicalAttributeRepository {

  List<ClinicalAttribute> getClinicalAttributesForStudies(Collection<String> studyIds);

  List<ClinicalAttribute> getClinicalAttributesForStudiesDetailed(Collection<String> studyIds);

  Map<String, ClinicalDataType> getClinicalAttributeDatatypeMap();

  Optional<ClinicalAttribute> getClinicalAttributeInStudy(
      String studyId, String clinicalAttributeId, ProjectionType projection);

  List<ClinicalAttribute> getClinicalAttributes(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaClinicalAttributes(Collection<String> studyIds);

  List<ClinicalAttributeCount> getClinicalAttributeCountsBySampleIds(
      Collection<SampleIdentifier> sampleIdentifiers);

  List<ClinicalAttributeCount> getClinicalAttributeCountsBySampleListId(String sampleListId);
}
