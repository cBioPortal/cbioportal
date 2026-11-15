package org.cbioportal.domain.studyview;

import java.io.Serializable;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.cbioportal.domain.profile.MolecularProfile;
import org.cbioportal.domain.profile.ProfileDatatype;

/**
 * Pure domain categorization of generic assay filters across sample/patient levels and
 * numerical/categorical datatypes. Zero DataSource enum branching (Invariant 8).
 */
public record CategorizedGenericAssayDataCountFilter(
    List<GenericAssayDataFilter> sampleNumericalGenericAssayDataFilters,
    List<GenericAssayDataFilter> sampleCategoricalGenericAssayDataFilters,
    List<GenericAssayDataFilter> patientNumericalGenericAssayDataFilters,
    List<GenericAssayDataFilter> patientCategoricalGenericAssayDataFilters)
    implements Serializable {

  public static final CategorizedGenericAssayDataCountFilter EMPTY =
      new CategorizedGenericAssayDataCountFilter(List.of(), List.of(), List.of(), List.of());

  public static CategorizedGenericAssayDataCountFilter fromProfiles(
      List<MolecularProfile> genericAssayProfiles,
      List<GenericAssayDataFilter> filters) {
    if (filters == null
        || filters.isEmpty()
        || genericAssayProfiles == null
        || genericAssayProfiles.isEmpty()) {
      return EMPTY;
    }

    Set<String> sampleNumericalTypes =
        genericAssayProfiles.stream()
            .filter(p -> !p.patientLevel() && p.datatype() == ProfileDatatype.LIMIT_VALUE)
            .map(CategorizedGenericAssayDataCountFilter::extractProfileTypeSuffix)
            .collect(Collectors.toSet());

    Set<String> sampleCategoricalTypes =
        genericAssayProfiles.stream()
            .filter(p -> !p.patientLevel() && isCategoricalDatatype(p.datatype()))
            .map(CategorizedGenericAssayDataCountFilter::extractProfileTypeSuffix)
            .collect(Collectors.toSet());

    Set<String> patientCategoricalTypes =
        genericAssayProfiles.stream()
            .filter(p -> p.patientLevel() && isCategoricalDatatype(p.datatype()))
            .map(CategorizedGenericAssayDataCountFilter::extractProfileTypeSuffix)
            .collect(Collectors.toSet());

    List<GenericAssayDataFilter> sampleNum =
        filters.stream().filter(f -> sampleNumericalTypes.contains(f.profileType())).toList();
    List<GenericAssayDataFilter> sampleCat =
        filters.stream().filter(f -> sampleCategoricalTypes.contains(f.profileType())).toList();
    List<GenericAssayDataFilter> patientCat =
        filters.stream().filter(f -> patientCategoricalTypes.contains(f.profileType())).toList();

    return new CategorizedGenericAssayDataCountFilter(
        sampleNum, sampleCat, List.of(), patientCat);
  }

  private static boolean isCategoricalDatatype(ProfileDatatype datatype) {
    return datatype == ProfileDatatype.CATEGORICAL || datatype == ProfileDatatype.DISCRETE;
  }

  private static String extractProfileTypeSuffix(MolecularProfile profile) {
    String prefix = profile.studyId() + "_";
    String stableId = profile.molecularProfileId();
    return stableId != null && stableId.startsWith(prefix)
        ? stableId.substring(prefix.length())
        : stableId;
  }
}