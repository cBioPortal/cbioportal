package org.cbioportal.application.rest.mapper;

import org.cbioportal.application.rest.response.SampleTreatmentReportDTO;
import org.cbioportal.domain.treatment.SampleTreatmentReport;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface SampleTreatmentReportMapper {
  SampleTreatmentReportMapper INSTANCE = Mappers.getMapper(SampleTreatmentReportMapper.class);

  @Mapping(target = "totalSamples", source = "totalSampleCount")
  @Mapping(target = "treatments", source = "sampleTreatments")
  SampleTreatmentReportDTO toDTO(SampleTreatmentReport sampleTreatmentReport);
}
