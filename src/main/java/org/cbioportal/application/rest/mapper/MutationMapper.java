package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.MutationDTO;
import org.cbioportal.domain.genomic.mutation.Mutation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(
    imports = JsonAnnotationMapperUtil.class,
    uses = {GeneMapper.class, AlleleSpecificCopyNumberMapper.class})
public interface MutationMapper {
  MutationMapper INSTANCE = Mappers.getMapper(MutationMapper.class);

  @Mapping(source = "tumorSeqAllele", target = "variantAllele")
  @Mapping(
      target = "namespaceColumns",
      expression = "java(JsonAnnotationMapperUtil.parseFlatJsonObject(mutation.annotationJson()))")
  MutationDTO toMutationDTO(Mutation mutation);

  List<MutationDTO> toDTOs(List<Mutation> mutationList);
}
