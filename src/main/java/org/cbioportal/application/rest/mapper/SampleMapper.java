package org.cbioportal.application.rest.mapper;

import java.util.List;
import org.cbioportal.application.rest.response.SampleDTO;
import org.cbioportal.domain.cohort.Sample;
import org.cbioportal.domain.common.StudyTokenUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(imports = StudyTokenUtils.class)
public interface SampleMapper {
  SampleMapper INSTANCE = Mappers.getMapper(SampleMapper.class);

  @Mapping(
      target = "uniqueSampleKey",
      expression =
          "java(sample.uniqueSampleKey() != null ? sample.uniqueSampleKey() : StudyTokenUtils.calculateBase64(sample.sampleId(), sample.studyId()))")
  @Mapping(
      target = "uniquePatientKey",
      expression =
          "java(sample.uniquePatientKey() != null ? sample.uniquePatientKey() : StudyTokenUtils.calculateBase64(sample.patientId(), sample.studyId()))")
  SampleDTO toSampleDTO(Sample sample);

  List<SampleDTO> toDtos(List<Sample> samples);
}
