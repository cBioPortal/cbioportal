package org.cbioportal.application.rest.mapper;

import org.cbioportal.application.rest.response.AlleleSpecificCopyNumberDTO;
import org.cbioportal.domain.genomic.mutation.AlleleSpecificCopyNumber;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface AlleleSpecificCopyNumberMapper {
  AlleleSpecificCopyNumberMapper INSTANCE = Mappers.getMapper(AlleleSpecificCopyNumberMapper.class);

  @Mapping(
      target = "ascnIntegerCopyNumber",
      expression = "java(parseIntegerOrNull(alleleSpecificCopyNumber.ascnIntegerCopyNumber()))")
  @Mapping(
      target = "ccfExpectedCopiesUpper",
      expression =
          "java(alleleSpecificCopyNumber.ccfExpectedCopiesUpper() == null ? null : alleleSpecificCopyNumber.ccfExpectedCopiesUpper().floatValue())")
  @Mapping(
      target = "ccfExpectedCopies",
      expression =
          "java(alleleSpecificCopyNumber.ccfExpectedCopies() == null ? null : alleleSpecificCopyNumber.ccfExpectedCopies().floatValue())")
  AlleleSpecificCopyNumberDTO toAlleleSpecificCopyNumberDTO(
      AlleleSpecificCopyNumber alleleSpecificCopyNumber);

  default Integer parseIntegerOrNull(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return Integer.parseInt(raw.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
