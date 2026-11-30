package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.StructuralVariantDTO;
import org.cbioportal.domain.genomic.sv.StructuralVariant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = JsonAnnotationMapperUtil.class)
public interface StructuralVariantMapper {
  StructuralVariantMapper INSTANCE = Mappers.getMapper(StructuralVariantMapper.class);

  @Mapping(
      target = "site1Position",
      expression =
          "java(structuralVariant.site1Position() == null ? null : structuralVariant.site1Position().intValue())")
  @Mapping(
      target = "site2Position",
      expression =
          "java(structuralVariant.site2Position() == null ? null : structuralVariant.site2Position().intValue())")
  @Mapping(
      target = "length",
      expression =
          "java(structuralVariant.length() == null ? null : structuralVariant.length().intValue())")
  @Mapping(
      target = "dnaSupport",
      expression =
          "java(structuralVariant.dnaSupport() == null ? null : structuralVariant.dnaSupport().toString())")
  @Mapping(
      target = "rnaSupport",
      expression =
          "java(structuralVariant.rnaSupport() == null ? null : structuralVariant.rnaSupport().toString())")
  @Mapping(target = "driverFilterAnn", source = "driverFilterAnnotation")
  @Mapping(target = "driverTiersFilterAnn", source = "driverTiersFilterAnnotation")
  @Mapping(
      target = "namespaceColumns",
      expression =
          "java(JsonAnnotationMapperUtil.parseNestedNamespaceMap(structuralVariant.annotationJson()))")
  StructuralVariantDTO toDto(StructuralVariant structuralVariant);

  List<StructuralVariantDTO> toDtos(List<StructuralVariant> structuralVariants);
}
