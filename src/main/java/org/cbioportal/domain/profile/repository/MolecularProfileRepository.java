package org.cbioportal.domain.profile.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cbioportal.domain.common.CountMeta;
import org.cbioportal.domain.common.ProjectionType;
import org.cbioportal.domain.profile.MolecularProfile;

public interface MolecularProfileRepository {

  Optional<MolecularProfile> getMolecularProfile(
      String molecularProfileId, ProjectionType projection);

  List<MolecularProfile> getMolecularProfiles(
      Collection<String> molecularProfileIds, ProjectionType projection);

  CountMeta getMetaMolecularProfiles(Collection<String> molecularProfileIds);

  List<MolecularProfile> getAllMolecularProfilesInStudies(
      Collection<String> studyIds,
      ProjectionType projection,
      int pageSize,
      int pageNumber,
      String sortBy,
      String direction);

  CountMeta getMetaMolecularProfilesInStudies(Collection<String> studyIds);

  List<MolecularProfile> getMolecularProfilesReferredBy(
      String referringMolecularProfileId, ProjectionType projection);

  List<MolecularProfile> getMolecularProfilesReferringTo(
      String referredMolecularProfileId, ProjectionType projection);

  Map<String, String> getAllMolecularProfileIdToStudyIdMap();
}
