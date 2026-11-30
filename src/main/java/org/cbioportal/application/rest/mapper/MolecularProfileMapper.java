package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.MolecularProfileDTO;
import org.cbioportal.domain.profile.MolecularProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(uses = CancerStudyMapper.class)
public interface MolecularProfileMapper {
  MolecularProfileMapper INSTANCE = Mappers.getMapper(MolecularProfileMapper.class);

  @Mapping(target = "study", source = "cancerStudy")
  @Mapping(
      target = "datatype",
      expression =
          "java(molecularProfile.datatype() == null ? null : molecularProfile.datatype().dbValue())")
  @Mapping(
      target = "pivotThreshold",
      expression =
          "java(molecularProfile.pivotThreshold() == null ? null : molecularProfile.pivotThreshold().doubleValue())")
  @Mapping(target = "sortOrder", source = "sortOrder")
  MolecularProfileDTO toDto(MolecularProfile molecularProfile);

  List<MolecularProfileDTO> toDtos(List<MolecularProfile> molecularProfiles);
}
